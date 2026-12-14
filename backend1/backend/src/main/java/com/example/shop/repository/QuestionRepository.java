package com.example.shop.repository;

import com.example.shop.entity.Question;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface QuestionRepository extends JpaRepository<Question, Long> {
    List<Question> findTop100ByBuyerIdOrderByIdDesc(Long buyerId);
    List<Question> findTop100BySellerIdOrderByIdDesc(Long sellerId);
    long countByBuyerIdAndProductIdAndAnswerIsNull(Long buyerId, Long productId);
}
