package com.example.shop.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.dto.Dtos.OrderResponse;
import com.example.shop.entity.CartItem;
import com.example.shop.entity.Order;
import com.example.shop.entity.OrderItem;
import com.example.shop.entity.OrderStatus;
import com.example.shop.entity.PaymentStatus;
import com.example.shop.entity.Product;
import com.example.shop.entity.Store;
import com.example.shop.entity.User;
import com.example.shop.exception.ApiException;
import com.example.shop.repository.CartItemRepository;
import com.example.shop.repository.OrderRepository;
import com.example.shop.repository.ProductRepository;
import com.example.shop.repository.StoreRepository;
import com.example.shop.repository.UserRepository;
import com.example.shop.security.AuthUser;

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
    private final ApplicationEventPublisher events;
    private final PricingService pricing;
    private final DeliveryService delivery;

    public OrderService(OrderRepository orders, CartItemRepository cart, ProductRepository products,
                        StoreRepository stores, UserRepository users, PaymentService payments,
                        ApplicationEventPublisher events, PricingService pricing,
                        DeliveryService delivery) {
        this.orders = orders;
        this.cart = cart;
        this.products = products;
        this.stores = stores;
        this.users = users;
        this.payments = payments;
        this.events = events;
        this.pricing = pricing;
        this.delivery = delivery;
    }

    /**
     * Checkout: cart ko store-wise alag orders mein todta hai (Shopify jaisa).
     * Poora method ek transaction hai: koi bhi item ka stock kam ho to sab rollback ho jata hai.
     */
    @Transactional
    public List<OrderResponse> checkout(@NonNull Long userId, String address, String couponCode, String paymentMethod) {
        boolean cod = "COD".equals(paymentMethod);
        delivery.requireDeliverable(address);
        List<CartItem> items = cart.findWithProductByUserId(userId);
        if (items.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "Your cart is empty.");

        Map<Long, List<CartItem>> byStore = new LinkedHashMap<>();
        for (CartItem ci : items) {
            Product p = ci.getProduct();
            if (!p.isActive() || !p.getStore().approved()) {
                throw new ApiException(HttpStatus.CONFLICT, "\"" + p.getTitle() + "\" is no longer available");
            }
            byStore.computeIfAbsent(p.getStore().getId(), k -> new ArrayList<>()).add(ci);
        }

        User user = users.getReferenceById(userId);
        List<Order> created = new ArrayList<>();
        List<Long> subtotals = byStore.values().stream()
                .map(l -> l.stream().mapToLong(ci -> ci.getProduct().getPricePaise() * ci.getQuantity()).sum())
                .toList();
        PricingService.Discount discount = pricing.discount(couponCode, userId, subtotals);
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
            long shipping = pricing.shipping(total);
            long off = created.size() == discount.orderIndex() ? discount.paise() : 0;
            o.setShippingPaise(shipping);
            o.setDiscountPaise(off);
            if (created.size() == discount.orderIndex()) o.setCouponCode(discount.code());
            o.setTotalPaise(total + shipping - off);
            // Coupon ka kharcha platform uthata hai, seller ka hissa kam nahi hota
            o.setCommissionPaise(total / 10 - off);
            if (cod) {
                if (o.getTotalPaise() > 500_000) {
                    throw new ApiException(HttpStatus.BAD_REQUEST, "Cash on Delivery is available up to Rs 5000 per order");
                }
                o.setPaymentMethod("COD");
                o.setStatus(OrderStatus.CONFIRMED);
            }
            Order saved = orders.save(o);
            events.publishEvent(new OrderEvent(saved.getId(),
                    cod ? OrderEvent.Type.CONFIRMED : OrderEvent.Type.PLACED));
            created.add(saved);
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
        if (!paid && !o.cod()) {
            if (next != OrderStatus.CANCELLED) {
                throw new ApiException(HttpStatus.CONFLICT,
                        "Order abhi paid nahi hai. Customer ke payment karne tak ise sirf cancel kiya ja sakta hai.");
            }
        } else if (!PAID_FLOW.getOrDefault(current, Set.of()).contains(next)) {
            throw new ApiException(HttpStatus.CONFLICT, current + " order ko " + next + " nahi kiya ja sakta");
        }

        if (next == OrderStatus.CANCELLED) {
            cancel(o, "Cancelled by the store");
            return Mapper.order(o);
        }
        o.setStatus(next);
        if (next == OrderStatus.SHIPPED) o.setShippedAt(java.time.Instant.now());
        if (next == OrderStatus.DELIVERED) o.setDeliveredAt(java.time.Instant.now());
        if (next == OrderStatus.DELIVERED && o.cod()) o.setPaymentStatus(PaymentStatus.PAID); // cash mil gaya
        OrderEvent.Type type = switch (next) {
            case CONFIRMED -> OrderEvent.Type.CONFIRMED;
            case SHIPPED -> OrderEvent.Type.SHIPPED;
            case DELIVERED -> OrderEvent.Type.DELIVERED;
            default -> null;
        };
        if (type != null) events.publishEvent(new OrderEvent(o.getId(), type));
        return Mapper.order(o);
    }

    /** Unpaid online order ko auto-cancel karke stock wapas karta hai (UnpaidOrderJob se). Dobara check karta hai ki order abhi bhi unpaid hai. */
    @Transactional
    public void expireUnpaid(Long id) {
        orders.findWithLockById(id)
                .filter(o -> o.getStatus() == OrderStatus.PENDING && o.getPaymentStatus() == PaymentStatus.UNPAID && !o.cod())
                .ifPresent(o -> cancel(o, "Payment was not completed in time"));
    }

    /** Customer sirf apna order, aur sirf ship hone se pehle, cancel kar sakta hai. */
    @Transactional
    public OrderResponse cancelByCustomer(Long id, Long userId, String reason) {
        Order o = orders.findWithLockById(id)
                .filter(x -> x.getUser().getId().equals(userId))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        if (o.getStatus() == OrderStatus.CANCELLED) return Mapper.order(o);
        if (o.getStatus() != OrderStatus.PENDING && o.getStatus() != OrderStatus.CONFIRMED) {
            throw new ApiException(HttpStatus.CONFLICT, "This order has already been shipped and cannot be cancelled.");
        }
        String note = reason == null || reason.isBlank() ? "" : ": " + reason.trim();
        cancel(o, "Cancelled by customer" + note);
        return Mapper.order(o);
    }

    @Transactional
    public OrderResponse retryRefund(Long id) {
        Order o = orders.findWithLockById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!"FAILED".equals(o.refundState())) {
            throw new ApiException(HttpStatus.CONFLICT, "This order has no failed refund");
        }
        payments.refund(o);
        if ("PROCESSED".equals(o.getRefundStatus())) {
            events.publishEvent(new OrderEvent(o.getId(), OrderEvent.Type.REFUND_PROCESSED));
        }
        return Mapper.order(o);
    }

    /** Cancel ka ek hi raasta: refund, stock wapas, status aur email. */
    private void cancel(Order o, String reason) {
        // Refund fail hua to exception -> poora transaction rollback, order cancel nahi hoga
        if (o.getPaymentStatus() == PaymentStatus.PAID) payments.refund(o);
        for (OrderItem i : o.getItems()) products.incrementStock(i.getProduct().getId(), i.getQuantity());
        o.setStatus(OrderStatus.CANCELLED);
        o.setCancelReason(reason);
        events.publishEvent(new OrderEvent(o.getId(), OrderEvent.Type.CANCELLED));
        if ("FAILED".equals(o.getRefundStatus())) {
            events.publishEvent(new OrderEvent(o.getId(), OrderEvent.Type.REFUND_FAILED));
        }
    }
}
