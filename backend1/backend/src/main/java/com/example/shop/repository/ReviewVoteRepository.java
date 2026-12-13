package com.example.shop.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.example.shop.entity.ReviewVote;

public interface ReviewVoteRepository extends JpaRepository<ReviewVote, Long> {
    long countByReviewId(Long reviewId);
    Optional<ReviewVote> findByReviewIdAndUserId(Long reviewId, Long userId);
}
