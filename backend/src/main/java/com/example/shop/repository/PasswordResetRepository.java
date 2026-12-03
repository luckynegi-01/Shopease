package com.example.shop.repository;

import com.example.shop.entity.PasswordReset;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;

public interface PasswordResetRepository extends JpaRepository<PasswordReset, Long> {
    Optional<PasswordReset> findFirstByUserIdOrderByIdDesc(Long userId);

    Optional<PasswordReset> findByResetTokenHash(String resetTokenHash);

    void deleteByUserId(Long userId);

    void deleteByExpiresAtBefore(Instant cutoff);
}
