package com.example.shop.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class Dtos {
    private Dtos() {}

    public record RegisterRequest(@NotBlank String name, @NotBlank @Email String email,
            @NotBlank @Size(min = 8, message = "The password must be at least 8 characters long.") String password,
            String role, String signupToken) {}
    public record LoginRequest(@NotBlank String email, @NotBlank String password) {}
    public record UserDto(Long id, String name, String email, String role) {}
    public record AuthResponse(UserDto user, String token) {}
    public record UpdateUserRequest(
            @Size(min = 2, message = "The name must be at least 2 characters long.") String name,
            @Email String email,
            @Size(min = 8, message = "The password must be at least 8 characters long.") String password,
            String role) {}
    public record StoreRequest(@NotBlank String name, String slug) {}
    public record StoreResponse(Long id, String name, String slug) {}
    public record ProductRequest(@NotBlank String title, String description,
            @NotNull @DecimalMin("0") BigDecimal price, @Min(0) Integer stock,
            String imageUrl, String category,
            String brand, BigDecimal mrp, String images, String features, String specs, String delivery, String returnPolicy) {}
    public record ProductUpdateRequest(String title, String description,
            @DecimalMin("0") BigDecimal price, @Min(0) Integer stock, String imageUrl, Boolean active,
            String category, String brand, BigDecimal mrp, String images, String features, String specs, String delivery, String returnPolicy) {}
    public record ProductResponse(Long id, Long storeId, String title, String description,
            long pricePaise, BigDecimal price, int stock, String imageUrl, boolean active,
            String category, String storeSlug, String brand, BigDecimal mrp, String images, String features, String specs, String delivery, String returnPolicy) {}
    public record ProductPage(List<ProductResponse> products, int page, int limit, long total) {}
    public record CartRequest(@NotNull Long productId, @Min(0) Integer quantity) {}
    public record CartItemResponse(Long productId, String title, String storeSlug, long pricePaise,
            BigDecimal price, int quantity, BigDecimal lineTotal, int stock, String imageUrl) {}
    public record CartResponse(List<CartItemResponse> items, BigDecimal total) {}
    public record CheckoutRequest(
            @NotBlank @Size(min = 10, message = "Please provide the complete shipping address.") String shippingAddress,
            @Size(max = 30) String couponCode,
            @Pattern(regexp = "ONLINE|COD") String paymentMethod) {}
    public record StatusRequest(@NotBlank String status) {}
    public record OrderItemResponse(Long productId, String title, long pricePaise, BigDecimal price, int quantity, String imageUrl) {}
    public record OrderResponse(Long id, String storeSlug, long totalPaise, BigDecimal total, String status,
            String paymentStatus, String shippingAddress, Instant createdAt, List<OrderItemResponse> items,
            BigDecimal commission, String refundStatus, Instant refundedAt, String cancelReason,
            BigDecimal shipping, BigDecimal discount, String couponCode,
            String paymentMethod) {}
    public record CancelRequest(@Size(max = 300, message = "Reason must be 300 characters or less.") String reason) {}
    public record CatalogProduct(Long id, String title, String description, BigDecimal price,
            int stock, String imageUrl, String storeName, String storeSlug, String category) {}
    public record AdminStoreResponse(Long id, String name, String slug, String ownerName, String ownerEmail) {}
    public record AdminProductResponse(Long id, String title, BigDecimal price, int stock,
            boolean active, String storeName, String storeSlug) {}
    public record AdminOrderResponse(Long id, String storeName, String customerName, String customerEmail,
            BigDecimal total, String status, String paymentStatus, Instant createdAt, BigDecimal commission,
            String refundStatus) {}
}