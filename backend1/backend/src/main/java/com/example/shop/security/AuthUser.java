package com.example.shop.security;

/** Token se nikla hua logged-in user. Controllers mein @AuthenticationPrincipal se milta hai. */
public record AuthUser(long id, String role) {}
