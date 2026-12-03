package com.example.shop.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/** Email background thread mein bhejne ke liye, taaki API turant jawab de. */
@Configuration
@EnableAsync
public class AsyncConfig {
}
