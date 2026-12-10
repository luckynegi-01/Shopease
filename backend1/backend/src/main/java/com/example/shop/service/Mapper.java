package com.example.shop.service;

import com.example.shop.dto.Dtos.*;
import com.example.shop.entity.*;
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
                p.getPricePaise(), Money.toRupees(p.getPricePaise()), p.getStock(), p.getImageUrl(), p.isActive());
    }

    static OrderResponse order(Order o) {
        var items = o.getItems().stream()
                .map(i -> new OrderItemResponse(i.getProduct().getId(), i.getTitle(), i.getPricePaise(),
                        Money.toRupees(i.getPricePaise()), i.getQuantity()))
                .toList();
        return new OrderResponse(o.getId(), o.getStore().getSlug(), o.getTotalPaise(),
                Money.toRupees(o.getTotalPaise()), o.getStatus().name(), o.getPaymentStatus().name(),
                o.getShippingAddress(), o.getCreatedAt(), items, Money.toRupees(o.commission()));
    }
}