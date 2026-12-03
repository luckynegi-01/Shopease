package com.example.shop.util;

public final class Slugs {
    private Slugs() {}

    public static String of(String s) {
        return s.toLowerCase().trim().replaceAll("[^a-z0-9]+", "-").replaceAll("^-+|-+$", "");
    }
}
