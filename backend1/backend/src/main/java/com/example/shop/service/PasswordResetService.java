package com.example.shop.service;

import com.example.shop.entity.PasswordReset;
import com.example.shop.entity.User;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.PasswordResetRepository;
import com.example.shop.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Base64;
import java.util.Deque;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Forgot password flow:
 * 1) request(email)            -> 6 digit code email par jata hai
 * 2) verify(email, code)       -> code sahi ho to ek single-use resetToken milta hai
 * 3) reset(token, newPassword) -> password badalta hai
 * Security: code hashed, 5 galat attempt par code band, resend 60s gap + 5/hour limit,
 * aur email exist karta hai ya nahi ye kabhi pata nahi chalta.
 */
@Service
public class PasswordResetService {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RNG = new SecureRandom();
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration WINDOW = Duration.ofHours(1);
    private static final Duration TOKEN_TTL = Duration.ofMinutes(15);

    private final UserRepository users;
    private final PasswordResetRepository resets;
    private final PasswordEncoder encoder;
    private final MailService mail;
    private final Duration codeTtl;
    private final Duration resendGap;
    private final int maxPerWindow;
    private final String dummyHash;
    private final Map<String, Deque<Instant>> requests = new ConcurrentHashMap<>();

    public PasswordResetService(UserRepository users, PasswordResetRepository resets, PasswordEncoder encoder,
                                MailService mail, @Value("${app.reset.code-ttl-minutes:10}") long ttlMinutes,
                                @Value("${app.reset.resend-seconds:60}") long resendSeconds,
                                @Value("${app.reset.max-per-hour:5}") int maxPerHour) {
        this.users = users;
        this.resets = resets;
        this.encoder = encoder;
        this.mail = mail;
        this.codeTtl = Duration.ofMinutes(Math.max(1, ttlMinutes));
        this.resendGap = Duration.ofSeconds(Math.max(0, resendSeconds));
        this.maxPerWindow = Math.max(1, maxPerHour);
        this.dummyHash = encoder.encode("not-a-real-code");
    }

    @Transactional
    public void request(String rawEmail) {
        String email = rawEmail.trim().toLowerCase();
        throttle(email);
        String code = String.format("%06d", RNG.nextInt(1_000_000));
        String codeHash = encoder.encode(code); // unknown email par bhi chalta hai, taaki response time same rahe
        Instant now = Instant.now();
        resets.deleteByExpiresAtBefore(now);
        users.findByEmail(email).ifPresentOrElse(u -> {
            resets.deleteByUserId(u.getId());
            PasswordReset r = new PasswordReset();
            r.setUser(u);
            r.setCodeHash(codeHash);
            r.setExpiresAt(now.plus(codeTtl));
            resets.save(r);
            mail.sendResetCode(u.getEmail(), u.getName(), code, codeTtl.toMinutes());
        }, () -> log.info("RESET: no account is registered with {} - so no email is sent (the user is not told this, on purpose).", email));
    }

    /** noRollbackFor: galat code par attempts count save hona chahiye, exception ke baad bhi. */
    @Transactional(noRollbackFor = ApiException.class)
    public String verify(String rawEmail, String code) {
        String email = rawEmail.trim().toLowerCase();
        PasswordReset r = users.findByEmail(email)
                .flatMap(u -> resets.findFirstByUserIdOrderByIdDesc(u.getId()))
                .orElse(null);
        if (r == null) {
            encoder.matches(code, dummyHash); // timing barabar rakhne ke liye
            throw invalid();
        }
        if (r.isVerified() || r.getExpiresAt().isBefore(Instant.now())) throw invalid();
        if (r.getAttempts() >= MAX_ATTEMPTS) {
            resets.delete(r);
            throw new ApiException(HttpStatus.BAD_REQUEST, "Too many wrong attempts. Please request a new code.");
        }
        if (!encoder.matches(code, r.getCodeHash())) {
            r.setAttempts(r.getAttempts() + 1);
            throw invalid();
        }
        byte[] raw = new byte[32];
        RNG.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        r.setResetTokenHash(sha256(token));
        r.setVerified(true);
        r.setExpiresAt(Instant.now().plus(TOKEN_TTL));
        return token;
    }

    @Transactional
    public void reset(String token, String newPassword) {
        PasswordReset r = resets.findByResetTokenHash(sha256(token))
                .filter(PasswordReset::isVerified)
                .filter(x -> x.getExpiresAt().isAfter(Instant.now()))
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST,
                        "This reset session has expired. Please start again."));
        User u = r.getUser();
        u.setPasswordHash(encoder.encode(newPassword));
        resets.deleteByUserId(u.getId());
    }

    /** Har email par: 60 second gap aur ghante mein max 5 requests (email exist kare ya nahi, same rule). */
    private void throttle(String email) {
        Instant now = Instant.now();
        if (requests.size() > 5000) {
            requests.entrySet().removeIf(e -> {
                synchronized (e.getValue()) {
                    return e.getValue().isEmpty() || e.getValue().peekLast().isBefore(now.minus(WINDOW));
                }
            });
        }
        Deque<Instant> q = requests.computeIfAbsent(email, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst().isBefore(now.minus(WINDOW))) q.pollFirst();
            if (!q.isEmpty() && q.peekLast().isAfter(now.minus(resendGap))) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Please wait a minute before requesting another code.");
            }
            if (q.size() >= maxPerWindow) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests. Please try again in an hour.");
            }
            q.addLast(now);
        }
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired code. Please try again.");
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}