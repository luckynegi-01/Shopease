package com.example.shop.service;

import org.springframework.web.util.HtmlUtils;

import java.util.List;
import java.util.Locale;

/** Order emails ka design aur text. Isme DB ya network nahi hai, isliye test karna aasan hai. */
final class OrderEmailTemplate {
    private OrderEmailTemplate() {}

    enum Audience { CUSTOMER, SELLER, ADMIN }

    record Line(String title, int quantity, long pricePaise) {}

    record View(long orderId, String customerName, String storeName, List<Line> items, long totalPaise,
                String address, boolean paid, String refundState, String cancelReason) {}

    record Content(String subject, String html, String text) {}

    private record Copy(String subject, String heading, String message, String color) {}

    static Content render(View v, OrderEvent.Type type, Audience to, String recipient,
                          String brand, String frontendUrl) {
        Copy c = copy(v, type, to);
        String link = frontendUrl + switch (to) {
            case CUSTOMER -> "/dashboard/orders";
            case SELLER -> "/seller/orders";
            case ADMIN -> "/admin/orders";
        };

        StringBuilder rows = new StringBuilder();
        StringBuilder lines = new StringBuilder();
        for (Line l : v.items()) {
            String amount = money(l.pricePaise() * l.quantity());
            rows.append("<tr><td style=\"padding:8px 0;border-bottom:1px solid #e3e8f2\">")
                    .append(esc(l.title())).append(" &times; ").append(l.quantity())
                    .append("</td><td align=\"right\" style=\"padding:8px 0;border-bottom:1px solid #e3e8f2\">")
                    .append(amount).append("</td></tr>");
            lines.append("- ").append(l.title()).append(" x ").append(l.quantity())
                    .append("  ").append(amount).append('\n');
        }

        String html = """
                <div style="font-family:Arial,Helvetica,sans-serif;background:#f3f6fb;padding:24px">
                 <div style="max-width:520px;margin:0 auto;background:#ffffff;border-radius:16px;overflow:hidden;border:1px solid #e3e8f2">
                  <div style="background:#05070d;padding:20px 28px;font-size:24px;font-weight:800;color:#ffffff">%s<span style="color:#ff8a00">.</span></div>
                  <div style="padding:28px;color:#14213d">
                   <h2 style="margin:0 0 12px;font-size:20px;color:%s">%s</h2>
                   <p style="margin:0 0 8px;font-size:15px">Hi %s,</p>
                   <p style="margin:0 0 20px;font-size:15px;color:#5b6784">%s</p>
                   <p style="margin:0 0 4px;font-size:13px;color:#8a93a8">Order #%d &middot; %s</p>
                   <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="font-size:14px">
                    %s
                    <tr><td style="padding:12px 0;font-weight:700">Total</td><td align="right" style="padding:12px 0;font-weight:700">%s</td></tr>
                   </table>
                   <p style="margin:8px 0 24px;font-size:13px;color:#5b6784">Ship to: %s</p>
                   <a href="%s" style="display:inline-block;background:#0f766e;color:#ffffff;text-decoration:none;border-radius:99px;padding:12px 24px;font-weight:700">View order</a>
                  </div>
                  <div style="background:#f7f9fc;padding:14px 28px;font-size:12px;color:#8a93a8">This is an automated message from %s.</div>
                 </div>
                </div>
                """.formatted(esc(brand), c.color(), esc(c.heading()), esc(recipient), esc(c.message()),
                v.orderId(), esc(v.storeName()), rows, money(v.totalPaise()), esc(v.address()), esc(link), esc(brand));

        String text = "Hi " + recipient + ",\n\n" + c.message() + "\n\nOrder #" + v.orderId() + " (" + v.storeName()
                + ")\n" + lines + "Total: " + money(v.totalPaise()) + "\nShip to: " + v.address()
                + "\n\nView order: " + link + "\n\n- Team " + brand;

        return new Content(c.subject(), html, text);
    }

    private static Copy copy(View v, OrderEvent.Type type, Audience to) {
        String id = "Order #" + v.orderId();
        String total = money(v.totalPaise());
        String green = "#0f766e", orange = "#b45309", red = "#c2410c";

        if (to == Audience.SELLER) {
            return type == OrderEvent.Type.CANCELLED
                    ? new Copy(id + " cancelled by customer", "Order cancelled",
                    "Please do not ship this order. " + reason(v), red)
                    : new Copy("New order #" + v.orderId(), "You have a new order",
                    (v.paid() ? "Payment of " + total + " was received." : "Cash on Delivery order of " + total + ".")
                            + " Please pack and ship this order.", green);
        }
        if (to == Audience.ADMIN) {
            return new Copy("ACTION NEEDED: refund failed for order #" + v.orderId(), "Refund failed",
                    "The refund of " + total + " to " + v.customerName()
                            + " failed. Retry it from the admin panel or the Razorpay dashboard.", red);
        }
        return switch (type) {
            case PLACED -> new Copy(id + " received", "We received your order",
                    "Please complete the payment to confirm your order.", orange);
            case CONFIRMED -> v.paid()
                    ? new Copy(id + " confirmed", "Payment successful",
                    "We received your payment of " + total + ". Your order is confirmed.", green)
                    : new Copy(id + " confirmed", "Order confirmed", "Your order is confirmed.", green);
            case SHIPPED -> new Copy(id + " shipped", "Your order is on the way",
                    "Your order has been shipped.", green);
            case DELIVERED -> new Copy(id + " delivered", "Delivered",
                    "Your order has been delivered. Thank you for shopping with us.", green);
            case CANCELLED -> new Copy(id + " cancelled", "Order cancelled", cancelledMessage(v), red);
            case REFUND_PROCESSED -> new Copy("Refund processed for order #" + v.orderId(), "Refund processed",
                    "Your refund of " + total + " has been processed. It can take 5-7 working days to show in your account.", green);
            case REFUND_FAILED -> new Copy("Refund delayed for order #" + v.orderId(), "Your refund is delayed",
                    "Your refund of " + total + " could not be completed yet. Our team has been informed and will follow up.", orange);
        };
    }

    private static String cancelledMessage(View v) {
        String base = "Your order was cancelled.";
        if (!v.paid()) return base;
        if ("PROCESSED".equals(v.refundState())) {
            return base + " Your refund of " + money(v.totalPaise())
                    + " has been processed. It can take 5-7 working days to show in your account.";
        }
        if ("PENDING".equals(v.refundState())) {
            return base + " A refund of " + money(v.totalPaise()) + " has been started. It usually takes 5-7 working days.";
        }
        return base + " We will update you about your refund.";
    }

    private static String reason(View v) {
        return v.cancelReason() == null ? "" : v.cancelReason();
    }

    static String money(long paise) {
        return String.format(Locale.US, "\u20B9%,.2f", paise / 100.0);
    }

    private static String esc(String s) {
        return s == null ? "" : HtmlUtils.htmlEscape(s, "UTF-8");
    }
}
