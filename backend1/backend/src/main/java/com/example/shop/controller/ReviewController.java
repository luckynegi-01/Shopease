package com.example.shop.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.entity.Review;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.ReviewRepository;
import com.example.shop.repository.UserRepository;
import com.example.shop.security.AuthUser;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/products/{id}/reviews")
public class ReviewController {
    public record ReviewRequest(@Min(1) @Max(5) int rating, @Size(max = 1000) String comment) {}
    public record ReviewView(Long id, String name, int rating, String comment) {}

    private final ReviewRepository reviews;
    private final UserRepository users;

    public ReviewController(ReviewRepository reviews, UserRepository users) {
        this.reviews = reviews;
        this.users = users;
    }

    @GetMapping
    public List<ReviewView> list(@PathVariable Long id) {
        return reviews.findByProductIdOrderByIdDesc(id).stream()
                .map(r -> new ReviewView(r.getId(), r.getName(), r.getRating(), r.getComment())).toList();
    }

    @PostMapping
    public void save(@PathVariable Long id, @AuthenticationPrincipal AuthUser user, @Valid @RequestBody ReviewRequest req) {
        if (!reviews.hasBought(user.id(), id))
            throw new ApiException(HttpStatus.FORBIDDEN, "Only customers who bought and paid for this product can review it.");
        Review r = reviews.findByUserIdAndProductId(user.id(), id).orElseGet(Review::new);
        r.setUserId(user.id());
        r.setProductId(id);
        r.setName(users.findById(user.id()).map(u -> u.getName()).orElse("Customer"));
        r.setRating(req.rating());
        r.setComment(req.comment());
        reviews.save(r);
    }
}
