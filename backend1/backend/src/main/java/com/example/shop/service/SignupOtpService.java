package com.example.shop.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.entity.SignupVerification;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.SignupVerificationRepository;
import com.example.shop.repository.UserRepository;

/**
 * Signup email verification:
 * 1) request(name, email)   -> 6 digit OTP email par jata hai
 * 2) verify(email, code)    -> OTP sahi ho to single-use signupToken milta hai
 * 3) consume(email, token)  -> register ke time token check hota hai (AuthService se)
 * Send-limits ab RateLimiter (database) se lagti hain, controller me.
 */
@Service
public class SignupOtpService {
    private static final SecureRandom RNG = new SecureRandom();
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration TOKEN_TTL = Duration.ofMinutes(20);

    private final UserRepository users;
    private final SignupVerificationRepository repo;
    private final PasswordEncoder encoder;
    private final MailService mail;
    private final Duration codeTtl;

    public SignupOtpService(UserRepository users, SignupVerificationRepository repo, PasswordEncoder encoder,
                            MailService mail, @Value("${app.reset.code-ttl-minutes:10}") long ttlMinutes) {
        this.users = users;
        this.repo = repo;
        this.encoder = encoder;
        this.mail = mail;
        this.codeTtl = Duration.ofMinutes(Math.max(1, ttlMinutes));
    }

    @Transactional
    public void request(String name, String rawEmail) {
        String email = rawEmail.trim().toLowerCase();
        if (users.existsByEmail(email)) {
            throw new ApiException(HttpStatus.CONFLICT, "This email is already registered. Please log in.");
        }
        String code = String.format("%06d", RNG.nextInt(1_000_000));
        Instant now = Instant.now();
        repo.deleteByExpiresAtBefore(now.minus(Duration.ofHours(1)));
        SignupVerification v = repo.findByEmail(email).orElseGet(SignupVerification::new);
        v.setEmail(email);
        v.setCodeHash(encoder.encode(code));
        v.setTokenHash(null);
        v.setVerified(false);
        v.setAttempts(0);
        v.setExpiresAt(now.plus(codeTtl));
        repo.save(v);
        mail.sendSignupCode(email, name == null ? "" : name.trim(), code, codeTtl.toMinutes());
    }

    /** noRollbackFor: galat code par attempts count save hona chahiye, exception ke baad bhi. */
    @Transactional(noRollbackFor = ApiException.class)
    public String verify(String rawEmail, String code) {
        String email = rawEmail.trim().toLowerCase();
        SignupVerification v = repo.findByEmail(email).orElseThrow(SignupOtpService::invalid);
        if (v.isVerified() || v.getExpiresAt().isBefore(Instant.now())) throw invalid();
        if (v.getAttempts() >= MAX_ATTEMPTS) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Too many wrong attempts. Please request a new code.");
        }
        if (!encoder.matches(code, v.getCodeHash())) {
            v.setAttempts(v.getAttempts() + 1);
            throw invalid();
        }
        byte[] raw = new byte[32];
        RNG.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        v.setTokenHash(sha256(token));
        v.setVerified(true);
        v.setExpiresAt(Instant.now().plus(TOKEN_TTL));
        return token;
    }

    /** Register ke time: email verified hona chahiye. Token ek hi baar chalta hai. */
    @Transactional
    public void consume(String rawEmail, String token) {
        String email = rawEmail.trim().toLowerCase();
        if (token == null || token.isBlank()) throw notVerified();
        SignupVerification v = repo.findByEmail(email).orElseThrow(SignupOtpService::notVerified);
        boolean ok = v.isVerified() && v.getTokenHash() != null
                && MessageDigest.isEqual(v.getTokenHash().getBytes(StandardCharsets.UTF_8),
                        sha256(token).getBytes(StandardCharsets.UTF_8))
                && v.getExpiresAt().isAfter(Instant.now());
        if (!ok) throw notVerified();
        repo.delete(v);
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired code. Please try again.");
    }

    private static ApiException notVerified() {
        return new ApiException(HttpStatus.BAD_REQUEST, "Please verify your email with the OTP first.");
    }

    private static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}