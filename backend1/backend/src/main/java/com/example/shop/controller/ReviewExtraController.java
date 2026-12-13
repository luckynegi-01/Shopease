package com.example.shop.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.entity.Review;
import com.example.shop.entity.ReviewPhoto;
import com.example.shop.entity.ReviewVote;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.ReviewPhotoRepository;
import com.example.shop.repository.ReviewVoteRepository;
import com.example.shop.security.AuthUser;

import jakarta.persistence.EntityManager;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Review ke photos aur "helpful" vote. */
@RestController
@RequestMapping("/api")
public class ReviewExtraController {
    public record Extra(Long reviewId, List<String> photos, long helpful, boolean voted, boolean mine) {}
    public record PhotoRequest(@NotNull @Size(max = 4) List<@NotNull @Size(max = 500)
            @Pattern(regexp = "https://res\\.cloudinary\\.com/\\S+") String> photos) {}

    private final ReviewPhotoRepository photos;
    private final ReviewVoteRepository votes;
    private final EntityManager em;

    public ReviewExtraController(ReviewPhotoRepository photos, ReviewVoteRepository votes, EntityManager em) {
        this.photos = photos;
        this.votes = votes;
        this.em = em;
    }

    @GetMapping("/products/{id}/review-extras")
    @Transactional(readOnly = true)
    public List<Extra> extras(@PathVariable Long id, @AuthenticationPrincipal AuthUser user) {
        return reviews(id).stream().map(r -> new Extra(r.getId(),
                photos.findByReviewId(r.getId()).map(p -> List.of(p.getUrls().split("\n"))).orElse(List.of()),
                votes.countByReviewId(r.getId()),
                user != null && votes.findByReviewIdAndUserId(r.getId(), user.id()).isPresent(),
                user != null && r.getUserId().equals(user.id()))).toList();
    }

    /** Sirf apne review par photos. */
    @PutMapping("/products/{id}/review-photos")
    @Transactional
    public void setPhotos(@PathVariable Long id, @AuthenticationPrincipal AuthUser user,
                          @Valid @RequestBody PhotoRequest req) {
        Review mine = reviews(id).stream().filter(r -> r.getUserId().equals(user.id())).findFirst()
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Write a review first"));
        ReviewPhoto row = photos.findByReviewId(mine.getId()).orElseGet(ReviewPhoto::new);
        if (req.photos().isEmpty()) {
            if (row.getId() != null) photos.delete(row);
            return;
        }
        row.setReviewId(mine.getId());
        row.setUrls(String.join("\n", req.photos()));
        photos.save(row);
    }

    /** Dobara dabane par vote hat jata hai. */
    @PostMapping("/reviews/{reviewId}/helpful")
    @Transactional
    public void helpful(@PathVariable Long reviewId, @AuthenticationPrincipal AuthUser user) {
        Review review = em.find(Review.class, reviewId);
        if (review == null) throw new ApiException(HttpStatus.NOT_FOUND, "Review not found");
        if (review.getUserId().equals(user.id())) {
            throw new ApiException(HttpStatus.CONFLICT, "You cannot vote on your own review");
        }
        votes.findByReviewIdAndUserId(reviewId, user.id()).ifPresentOrElse(votes::delete, () -> {
            ReviewVote v = new ReviewVote();
            v.setReviewId(reviewId);
            v.setUserId(user.id());
            votes.save(v);
        });
    }

    private List<Review> reviews(Long productId) {
        return em.createQuery("select r from Review r where r.productId = :id", Review.class)
                .setParameter("id", productId).getResultList();
    }
}
