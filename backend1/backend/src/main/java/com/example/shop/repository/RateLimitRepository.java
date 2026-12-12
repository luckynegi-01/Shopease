package com.example.shop.repository;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.example.shop.entity.RateLimit;

import jakarta.persistence.LockModeType;

public interface RateLimitRepository extends JpaRepository<RateLimit, String> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from RateLimit r where r.bucket = :bucket")
    Optional<RateLimit> findForUpdate(@Param("bucket") String bucket);

    @Modifying
    @Query("delete from RateLimit r where r.windowStart < :before")
    int deleteOlderThan(@Param("before") Instant before);
}