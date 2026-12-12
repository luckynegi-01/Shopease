package com.example.shop.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.shop.entity.RateLimit;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.RateLimitRepository;

/**
 * Rate limiting jo database mein save hoti hai (rate_limits table), isliye server restart par reset nahi hoti.
 * IMPORTANT: Ise controller se call karo, kisi @Transactional service ke andar se nahi
 * (hikari pool chhota hai, nested transaction se connections khatam ho sakte hain).
 * Agar DB error aaye to request allow hoti hai (fail-open) taaki site band na ho.
 */
@Service
public class RateLimiter {
    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);
    private static final Duration LOGIN_WINDOW = Duration.ofMinutes(15);
    private static final Duration HOUR = Duration.ofHours(1);
    private static final String LOGIN_MSG = "Too many failed login attempts. Please try again in 15 minutes.";

    private final RateLimitRepository repo;
    private final TransactionTemplate tx;
    private final int loginIpMax;
    private final int loginAccountMax;
    private final int otpIpMax;
    private final int otpPerHour;
    private final Duration otpGap;

    public RateLimiter(RateLimitRepository repo, TransactionTemplate tx,
                       @Value("${app.ratelimit.login-ip-max:30}") int loginIpMax,
                       @Value("${app.ratelimit.login-account-max:5}") int loginAccountMax,
                       @Value("${app.ratelimit.otp-ip-max:10}") int otpIpMax,
                       @Value("${app.reset.max-per-hour:5}") int otpPerHour,
                       @Value("${app.reset.resend-seconds:60}") long resendSeconds) {
        this.repo = repo;
        this.tx = tx;
        this.loginIpMax = Math.max(1, loginIpMax);
        this.loginAccountMax = Math.max(1, loginAccountMax);
        this.otpIpMax = Math.max(1, otpIpMax);
        this.otpPerHour = Math.max(1, otpPerHour);
        this.otpGap = Duration.ofSeconds(Math.max(0, resendSeconds));
    }

    // ---------------- Login ----------------

    /** Login se pehle call karo: IP ya account block ho to 429 throw karta hai. */
    public void loginAllowed(String ip, String email) {
        blocked("login:ip:" + ip, loginIpMax, LOGIN_WINDOW);
        blocked(key("login:acct", email), loginAccountMax, LOGIN_WINDOW);
    }

    /** Galat password par call karo. */
    public void loginFailed(String ip, String email) {
        fail("login:ip:" + ip, LOGIN_WINDOW);
        fail(key("login:acct", email), LOGIN_WINDOW);
    }

    /** Sahi login par us account ka counter saaf. */
    public void loginSucceeded(String email) {
        clear(key("login:acct", email));
    }

    // ---------------- OTP / reset code bhejna ----------------

    /** scope: "signup" ya "reset". Gap (60s), ghante ka limit (har email par) aur IP ka limit. */
    public void otpSend(String scope, String email, String ip) {
        hit(key("otp-gap:" + scope, email), 1, otpGap, "Please wait a minute before requesting another code.");
        hit(key("otp-hour:" + scope, email), otpPerHour, HOUR, "Too many requests. Please try again in an hour.");
        hit("otp-ip:" + scope + ":" + ip, otpIpMax, HOUR, "Too many requests from your network. Please try again later.");
    }

    // ---------------- Core ----------------

    private void blocked(String bucket, int max, Duration window) {
        boolean over = false;
        try {
            Boolean r = tx.execute(s -> repo.findById(bucket)
                    .filter(x -> active(x, window) && x.getHits() >= max).isPresent());
            over = Boolean.TRUE.equals(r);
        } catch (DataAccessException e) {
            log.error("Rate limiter read failed (allowing request): {}", e.getMessage());
        }
        if (over) {
            log.warn("RATE LIMIT blocked: {}", bucket);
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, LOGIN_MSG);
        }
    }

    /** Ek hit gino; limit pehle hi poori ho chuki ho to 429. */
    private void hit(String bucket, int max, Duration window, String message) {
        boolean allowed = true;
        try {
            Boolean r = withRetry(() -> tx.execute(s -> {
                RateLimit x = lockOrCreate(bucket, window);
                if (x.getHits() >= max) return false;
                x.setHits(x.getHits() + 1);
                return true;
            }));
            allowed = !Boolean.FALSE.equals(r);
        } catch (DataAccessException e) {
            log.error("Rate limiter write failed (allowing request): {}", e.getMessage());
        }
        cleanupSometimes();
        if (!allowed) {
            log.warn("RATE LIMIT blocked: {}", bucket);
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, message);
        }
    }

    private void fail(String bucket, Duration window) {
        try {
            withRetry(() -> tx.execute(s -> {
                RateLimit x = lockOrCreate(bucket, window);
                x.setHits(x.getHits() + 1);
                return true;
            }));
        } catch (DataAccessException e) {
            log.error("Rate limiter write failed: {}", e.getMessage());
        }
        cleanupSometimes();
    }

    private void clear(String bucket) {
        try {
            tx.executeWithoutResult(s -> repo.deleteById(bucket));
        } catch (DataAccessException e) {
            log.error("Rate limiter clear failed: {}", e.getMessage());
        }
    }

    private RateLimit lockOrCreate(String bucket, Duration window) {
        Instant now = Instant.now();
        RateLimit r = repo.findForUpdate(bucket).orElse(null);
        if (r == null) {
            r = new RateLimit();
            r.setBucket(bucket);
            r.setHits(0);
            r.setWindowStart(now);
            return repo.saveAndFlush(r); // do request ek saath pehli baar aayein to duplicate error -> retry
        }
        if (!active(r, window)) {
            r.setHits(0);
            r.setWindowStart(now);
        }
        return r;
    }

    private static boolean active(RateLimit r, Duration window) {
        return r.getWindowStart().plus(window).isAfter(Instant.now());
    }

    private static <T> T withRetry(Supplier<T> action) {
        try {
            return action.get();
        } catch (DataIntegrityViolationException e) {
            return action.get(); // race: dusri request ne row bana di, ab lock karke chalayenge
        }
    }

    private void cleanupSometimes() {
        if (ThreadLocalRandom.current().nextInt(100) != 0) return;
        try {
            tx.executeWithoutResult(s -> repo.deleteOlderThan(Instant.now().minus(Duration.ofDays(1))));
        } catch (DataAccessException e) {
            log.warn("Rate limiter cleanup failed: {}", e.getMessage());
        }
    }

    /** Email jaisi values hash karke key banate hain (lambi/ajeeb input se key length error na aaye). */
    static String key(String prefix, String value) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256")
                    .digest(value.trim().toLowerCase().getBytes(StandardCharsets.UTF_8));
            return prefix + ":" + HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}