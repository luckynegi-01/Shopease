package com.example.shop.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.JsonNode;

/** Shiprocket se AWB ki live tracking. Token 9 din cache hota hai, har AWB ka result 2 minute. */
@Service
public class ShiprocketService {
    private static final Logger log = LoggerFactory.getLogger(ShiprocketService.class);
    private static final String BASE = "https://apiv2.shiprocket.in/v1/external";

    public record Activity(String date, String activity, String location) {}
    public record Live(String status, String trackUrl, List<Activity> activities) {}
    private record Cached(Live live, long at) {}

    private final RestClient http = RestClient.create();
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();
    private final String email, password;
    private volatile String token;
    private volatile long tokenAt;

    public ShiprocketService(@Value("${app.shiprocket.email:}") String email,
                             @Value("${app.shiprocket.password:}") String password) {
        this.email = email.trim();
        this.password = password;
    }

    public boolean enabled() { return !email.isEmpty() && !password.isEmpty(); }

    /** null = tracking abhi available nahi (configured nahi / AWB galat / Shiprocket down). */
    public Live track(String awb) {
        if (!enabled() || awb == null || awb.isBlank()) return null;
        Cached c = cache.get(awb);
        if (c != null && System.currentTimeMillis() - c.at() < 120_000) return c.live();
        Live live = fetch(awb, false);
        if (live != null) cache.put(awb, new Cached(live, System.currentTimeMillis()));
        return live;
    }

    private Live fetch(String awb, boolean retried) {
        try {
            JsonNode root = http.get().uri(BASE + "/courier/track/awb/{awb}", awb)
                    .header("Authorization", "Bearer " + token()).retrieve().body(JsonNode.class);
            JsonNode d = root == null ? null : root.path("tracking_data");
            if (d == null || d.path("track_status").asInt(0) != 1) return null;
            List<Activity> acts = new ArrayList<>();
            for (JsonNode a : d.path("shipment_track_activities")) {
                acts.add(new Activity(a.path("date").asText(""), a.path("activity").asText(""), a.path("location").asText("")));
            }
            String status = d.path("shipment_track").path(0).path("current_status").asText("In transit");
            return new Live(status, d.path("track_url").asText(""), acts);
        } catch (HttpClientErrorException.Unauthorized e) {
            token = null; // token expire ho gaya: ek baar dobara login karke try
            return retried ? null : fetch(awb, true);
        } catch (Exception e) {
            log.warn("Shiprocket tracking failed for {}: {}", awb, e.getMessage());
            return null;
        }
    }

    private synchronized String token() {
        if (token == null || System.currentTimeMillis() - tokenAt > 9L * 24 * 3600 * 1000) {
            JsonNode r = http.post().uri(BASE + "/auth/login").contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("email", email, "password", password)).retrieve().body(JsonNode.class);
            token = r == null ? null : r.path("token").asText(null);
            tokenAt = System.currentTimeMillis();
            if (token == null) throw new IllegalStateException("Shiprocket login failed");
        }
        return token;
    }
}
