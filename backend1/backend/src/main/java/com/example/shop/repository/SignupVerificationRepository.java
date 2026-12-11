package com.example.shop.repository;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shop.entity.SignupVerification;

public interface SignupVerificationRepository extends JpaRepository<SignupVerification, Long> {
    Optional<SignupVerification> findByEmail(String email);

    void deleteByExpiresAtBefore(Instant cutoff);
}