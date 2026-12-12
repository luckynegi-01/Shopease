package com.example.shop.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.entity.PasswordReset;
import com.example.shop.entity.User;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.PasswordResetRepository;
import com.example.shop.repository.UserRepository;

/**
 * Forgot password flow:
 * 1) request(email)            -> 6 digit code email par jata hai
 * 2) verify(email, code)       -> code sahi ho to ek single-use resetToken milta hai
 * 3) reset(token, newPassword) -> password badalta hai
 * Security: code hashed, 5 galat attempt par code band, aur email exist karta hai ya nahi ye kabhi pata nahi chalta.
 * Send-limits (60s gap, 5/hour, IP limit) RateLimiter (database) se controller me lagti hain.
 */
@Service
public class PasswordResetService {
    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RNG = new SecureRandom();
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration TOKEN_TTL = Duration.ofMinutes(15);

    private final UserRepository users;
    private final PasswordResetRepository resets;
    private final PasswordEncoder encoder;
    private final MailService mail;
    private final Duration codeTtl;
    private final String dummyHash;

    public PasswordResetService(UserRepository users, PasswordResetRepository resets, PasswordEncoder encoder,
                                MailService mail, @Value("${app.reset.code-ttl-minutes:10}") long ttlMinutes) {
        this.users = users;
        this.resets = resets;
        this.encoder = encoder;
        this.mail = mail;
        this.codeTtl = Duration.ofMinutes(Math.max(1, ttlMinutes));
        this.dummyHash = encoder.encode("not-a-real-code");
    }

    @Transactional
    public void request(String rawEmail) {
        String email = rawEmail.trim().toLowerCase();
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