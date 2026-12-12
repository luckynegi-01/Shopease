package com.example.shop.util;

import jakarta.servlet.http.HttpServletRequest;

public final class ClientIp {
    private ClientIp() {}

    /**
     * Render proxy ke peeche asli IP chahiye. application.properties mein
     * server.forward-headers-strategy=native hai, isliye Tomcat X-Forwarded-For se getRemoteAddr() sahi kar deta hai.
     */
    public static String of(HttpServletRequest req) {
        String ip = req.getRemoteAddr();
        if (ip == null || ip.isBlank()) return "unknown";
        return ip.length() > 64 ? ip.substring(0, 64) : ip;
    }
}