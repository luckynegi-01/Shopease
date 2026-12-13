package com.example.shop.service;

import com.example.shop.dto.Dtos.OrderItemResponse;
import com.example.shop.dto.Dtos.OrderResponse;
import com.example.shop.dto.Dtos.ProductResponse;
import com.example.shop.dto.Dtos.StoreResponse;
import com.example.shop.dto.Dtos.UserDto;
import com.example.shop.entity.Order;
import com.example.shop.entity.Product;
import com.example.shop.entity.Store;
import com.example.shop.entity.User;
import com.example.shop.util.Money;

final class Mapper {
    private Mapper() {}

    static UserDto user(User u) {
        return new UserDto(u.getId(), u.getName(), u.getEmail(), u.getRole().name());
    }

    static StoreResponse store(Store s) {
        return new StoreResponse(s.getId(), s.getName(), s.getSlug());
    }

    static ProductResponse product(Product p) {
        return new ProductResponse(p.getId(), p.getStore().getId(), p.getTitle(), p.getDescription(),
                p.getPricePaise(), Money.toRupees(p.getPricePaise()), p.getStock(), p.getImageUrl(), p.isActive(),
                p.getCategory(), p.getStore().getSlug(), p.getBrand(),
                p.getMrpPaise() == null ? null : Money.toRupees(p.getMrpPaise()),
                p.getImages(), p.getFeatures(), p.getSpecs(), p.getDelivery(), p.getReturnPolicy());
    }

    static OrderResponse order(Order o) {
        var items = o.getItems().stream()
                .map(i -> new OrderItemResponse(i.getProduct().getId(), i.getTitle(), i.getPricePaise(),
                        Money.toRupees(i.getPricePaise()), i.getQuantity(), i.getProduct().getImageUrl()))
                .toList();
        return new OrderResponse(o.getId(), o.getStore().getSlug(), o.getTotalPaise(),
                Money.toRupees(o.getTotalPaise()), o.getStatus().name(), o.getPaymentStatus().name(),
                o.getShippingAddress(), o.getCreatedAt(), items, Money.toRupees(o.commission()),
                o.refundState(), o.getRefundedAt(), o.getCancelReason(),
                Money.toRupees(o.getShippingPaise() == null ? 0 : o.getShippingPaise()),
                Money.toRupees(o.getDiscountPaise() == null ? 0 : o.getDiscountPaise()), o.getCouponCode(),
                o.cod() ? "COD" : "ONLINE");
    }
}