package com.example.shop.config;

import com.example.shop.entity.*;
import com.example.shop.repository.*;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

 
@Component
public class DataSeeder implements CommandLineRunner {
    private final UserRepository users;
    private final StoreRepository stores;
    private final ProductRepository products;
    private final PasswordEncoder encoder;

    public DataSeeder(UserRepository users, StoreRepository stores, ProductRepository products, PasswordEncoder encoder) {
        this.users = users;
        this.stores = stores;
        this.products = products;
        this.encoder = encoder;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (stores.existsBySlug("shopease")) return;
        User admin = new User();
        admin.setName("ShopEase Admin");
        admin.setEmail("admin@shopease.com");
        admin.setPasswordHash(encoder.encode("Admin@12345"));
        admin.setRole(Role.ADMIN);
        users.save(admin);

        Store s = new Store();
        s.setOwner(admin);
        s.setName("ShopEase 3D");
        s.setSlug("shopease");
        stores.save(s);

        add(s, "Aero Pro Headphones", "Active noise cancelling wireless headphones, 40 hour battery.", 8999, 40, "🎧");
        add(s, "Nova Smart Watch", "AMOLED display, heart-rate and sleep tracking, 7 day battery.", 5499, 25, "⌚");
        add(s, "Pulse Mechanical Keyboard", "Hot-swappable switches with RGB backlight.", 4299, 30, "⌨️");
        add(s, "Orbit Wireless Mouse", "Ergonomic, 8000 DPI, silent clicks.", 1799, 60, "🖱️");
        add(s, "Lumen Desk Lamp", "Touch dimmer, 3 colour modes, USB-C powered.", 1299, 45, "💡");
        add(s, "Vertex Backpack", "Water-resistant 25L backpack with laptop sleeve.", 2499, 35, "🎒");
        add(s, "Echo Bluetooth Speaker", "360 degree sound, IPX6 waterproof.", 3299, 20, "🔊");
        add(s, "Zen Sneakers", "Lightweight everyday running sneakers.", 3999, 50, "👟");
    }

    private void add(Store s, String title, String desc, long rupees, int stock, String emoji) {
        Product p = new Product();
        p.setStore(s);
        p.setTitle(title);
        p.setDescription(desc);
        p.setPricePaise(rupees * 100);
        p.setStock(stock);
        p.setImageUrl(emoji);
        products.save(p);
    }
}
