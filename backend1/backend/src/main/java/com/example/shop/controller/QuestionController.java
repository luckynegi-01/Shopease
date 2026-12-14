package com.example.shop.controller;

import com.example.shop.entity.Product;
import com.example.shop.entity.Question;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.ProductRepository;
import com.example.shop.repository.QuestionRepository;
import com.example.shop.security.AuthUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/questions")
public class QuestionController {
    public record Ask(@NotNull Long productId, @NotBlank @Size(max = 500) String question) {}
    public record Answer(@NotBlank @Size(max = 1000) String answer) {}

    private final QuestionRepository questions;
    private final ProductRepository products;

    public QuestionController(QuestionRepository questions, ProductRepository products) {
        this.questions = questions;
        this.products = products;
    }

    /** Buyer ke apne sawaal. */
    @GetMapping("/mine")
    public List<Question> mine(@AuthenticationPrincipal AuthUser user) {
        return questions.findTop100ByBuyerIdOrderByIdDesc(user.id());
    }

    /** Seller ke products par aaye sawaal. */
    @GetMapping("/inbox")
    public List<Question> inbox(@AuthenticationPrincipal AuthUser user) {
        return questions.findTop100BySellerIdOrderByIdDesc(user.id());
    }

    @PostMapping
    @Transactional
    public Question ask(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody Ask req) {
        Product p = products.findByIdAndActiveTrue(req.productId())
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        Long seller = p.getStore().getOwner().getId();
        if (seller.equals(user.id())) throw new ApiException(HttpStatus.CONFLICT, "This is your own product");
        if (questions.countByBuyerIdAndProductIdAndAnswerIsNull(user.id(), p.getId()) >= 3) {
            throw new ApiException(HttpStatus.CONFLICT, "Please wait for the seller to reply");
        }
        Question q = new Question();
        q.setProductId(p.getId());
        q.setProductTitle(p.getTitle());
        q.setBuyerId(user.id());
        q.setSellerId(seller);
        q.setQuestion(req.question().trim());
        return questions.save(q);
    }

    @PutMapping("/{id}/answer")
    @Transactional
    public Question answer(@PathVariable Long id, @AuthenticationPrincipal AuthUser user,
                           @Valid @RequestBody Answer req) {
        Question q = questions.findById(id)
                .filter(x -> x.getSellerId().equals(user.id()) || "ADMIN".equals(user.role()))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found"));
        q.setAnswer(req.answer().trim());
        return q;
    }
}
