package com.example.shop.service;

import com.example.shop.dto.Dtos.*;
import com.example.shop.entity.*;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.*;
import com.example.shop.security.AuthUser;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class OrderService {
    /** PAID order ke liye allowed status badlaav. Unpaid order sirf CANCELLED ho sakta hai. */
    private static final Map<OrderStatus, Set<OrderStatus>> PAID_FLOW = Map.of(
            OrderStatus.PENDING, Set.of(OrderStatus.CONFIRMED, OrderStatus.CANCELLED),
            OrderStatus.CONFIRMED, Set.of(OrderStatus.SHIPPED, OrderStatus.CANCELLED),
            OrderStatus.SHIPPED, Set.of(OrderStatus.DELIVERED));

    private final OrderRepository orders;
    private final CartItemRepository cart;
    private final ProductRepository products;
    private final StoreRepository stores;
    private final UserRepository users;
    private final PaymentService payments;

    public OrderService(OrderRepository orders, CartItemRepository cart, ProductRepository products,
                        StoreRepository stores, UserRepository users, PaymentService payments) {
        this.orders = orders;
        this.cart = cart;
        this.products = products;
        this.stores = stores;
        this.users = users;
        this.payments = payments;
    }

    /**
     * Checkout: cart ko store-wise alag orders mein todta hai (Shopify jaisa).
     * Poora method ek transaction hai: koi bhi item ka stock kam ho to sab rollback ho jata hai.
     */
    @Transactional
    public List<OrderResponse> checkout(@NonNull Long userId, String address) {
        List<CartItem> items = cart.findWithProductByUserId(userId);
        if (items.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "Your cart is empty.");

        Map<Long, List<CartItem>> byStore = new LinkedHashMap<>();
        for (CartItem ci : items) {
            Product p = ci.getProduct();
            if (!p.isActive()) {
                throw new ApiException(HttpStatus.CONFLICT, "\"" + p.getTitle() + "\" is no longer available");
            }
            byStore.computeIfAbsent(p.getStore().getId(), k -> new ArrayList<>()).add(ci);
        }

        User user = users.getReferenceById(userId);
        List<Order> created = new ArrayList<>();
        for (List<CartItem> list : byStore.values()) {
            Order o = new Order();
            o.setUser(user);
            o.setStore(list.get(0).getProduct().getStore());
            o.setShippingAddress(address.trim());
            long total = 0;
            for (CartItem ci : list) {
                Product p = ci.getProduct();
                // Atomic stock kam karna: stock kam hua to 0 rows update hongi
                if (products.decrementStock(p.getId(), ci.getQuantity()) == 0) {
                    throw new ApiException(HttpStatus.CONFLICT, "\"" + p.getTitle() + "\" is out of stock");
                }
                OrderItem oi = new OrderItem();
                oi.setOrder(o);
                oi.setProduct(p);
                oi.setTitle(p.getTitle());
                oi.setPricePaise(p.getPricePaise());
                oi.setQuantity(ci.getQuantity());
                o.getItems().add(oi);
                total += p.getPricePaise() * ci.getQuantity();
            }
            o.setTotalPaise(total);
            created.add(orders.save(o));
        }
        cart.deleteAll(items);
        return created.stream().map(Mapper::order).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> myOrders(Long userId) {
        return orders.findByUserIdOrderByIdDesc(userId).stream().map(Mapper::order).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> storeOrders(String slug, AuthUser user) {
        Store s = stores.findBySlug(slug).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Store not found"));
        Access.requireOwner(s, user);
        return orders.findByStoreIdOrderByIdDesc(s.getId()).stream().map(Mapper::order).toList();
    }

    /**
     * Rules:
     *  - UNPAID order: sirf CANCEL ho sakta hai (confirm/ship/deliver tabhi jab customer pay kar de).
     *  - PAID order: PENDING -> CONFIRMED -> SHIPPED -> DELIVERED. SHIPPED ke baad cancel nahi.
     *  - PAID order cancel hone par Razorpay se automatic refund hota hai; refund fail ho to cancel bhi nahi hota.
     */
    @Transactional
    public OrderResponse updateStatus(Long id, AuthUser user, String statusText) {
        OrderStatus next;
        try {
            next = OrderStatus.valueOf(statusText.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ApiException(HttpStatus.BAD_REQUEST,
                    "status in mein se ho: PENDING, CONFIRMED, SHIPPED, DELIVERED, CANCELLED");
        }
        Order o = orders.findWithLockById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order nahi mila"));
        Access.requireOwner(o.getStore(), user);

        OrderStatus current = o.getStatus();
        if (current == next) return Mapper.order(o);
        if (current == OrderStatus.DELIVERED || current == OrderStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, current + " order change nahi ho sakta");
        }

        boolean paid = o.getPaymentStatus() == PaymentStatus.PAID;
        if (!paid) {
            if (next != OrderStatus.CANCELLED) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Order abhi paid nahi hai. Customer ke payment karne tak ise sirf cancel kiya ja sakta hai.");
            }
        } else if (!PAID_FLOW.getOrDefault(current, Set.of()).contains(next)) {
            throw new ApiException(HttpStatus.CONFLICT, current + " order ko " + next + " nahi kiya ja sakta");
        }

        if (next == OrderStatus.CANCELLED) {
            if (paid) payments.refund(o); // fail hua to exception -> poora transaction rollback, order cancel nahi hoga
            for (OrderItem i : o.getItems()) products.incrementStock(i.getProduct().getId(), i.getQuantity());
        }
        o.setStatus(next);
        return Mapper.order(o);
    }
}