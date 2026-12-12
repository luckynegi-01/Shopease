package com.example.shop.config;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.entity.Product;
import com.example.shop.entity.Role;
import com.example.shop.entity.Store;
import com.example.shop.entity.User;
import com.example.shop.repository.ProductRepository;
import com.example.shop.repository.StoreRepository;
import com.example.shop.repository.UserRepository;

/**
 * Admin account ab environment variables se banta hai: ADMIN_EMAIL aur ADMIN_PASSWORD (min 12 characters).
 * Code mein koi password nahi hai. Agar dono set nahi hain to admin/demo store nahi banta.
 * ADMIN_PASSWORD badalkar redeploy karoge to admin ka password bhi badal jayega (rotation).
 */
@Component
public class DataSeeder implements CommandLineRunner {
    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);
    private static final String LEGACY_EMAIL = "admin@shopease.com";
    private static final String LEGACY_PASSWORD = "Admin@12345"; // purane code ka default, ab sirf band karne ke liye
    private static final int MIN_PASSWORD_LENGTH = 12;

    private final UserRepository users;
    private final StoreRepository stores;
    private final ProductRepository products;
    private final PasswordEncoder encoder;
    private final String adminEmail;
    private final String adminPassword;

    public DataSeeder(UserRepository users, StoreRepository stores, ProductRepository products, PasswordEncoder encoder,
                      @Value("${app.admin.email:}") String adminEmail,
                      @Value("${app.admin.password:}") String adminPassword) {
        this.users = users;
        this.stores = stores;
        this.products = products;
        this.encoder = encoder;
        this.adminEmail = adminEmail == null ? "" : adminEmail.trim().toLowerCase();
        this.adminPassword = adminPassword == null ? "" : adminPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        User admin = ensureAdmin();
        disableLegacyAdmin();
        if (admin != null && !stores.existsBySlug("shopease")) seedDemoStore(admin);
    }

    private User ensureAdmin() {
        if (adminEmail.isEmpty() || adminPassword.isEmpty()) {
            log.warn("ADMIN_EMAIL / ADMIN_PASSWORD set nahi hain - admin account create/update nahi hua.");
            return null;
        }
        if (adminPassword.length() < MIN_PASSWORD_LENGTH) {
            log.error("ADMIN_PASSWORD kam se kam {} characters ka hona chahiye - admin account create/update nahi hua.",
                    MIN_PASSWORD_LENGTH);
            return null;
        }
        User admin = users.findByEmail(adminEmail).orElse(null);
        if (admin == null) {
            admin = new User();
            admin.setName("ShopEase Admin");
            admin.setEmail(adminEmail);
            admin.setPasswordHash(encoder.encode(adminPassword));
            admin.setRole(Role.ADMIN);
            log.info("Admin account created: {}", adminEmail);
            return users.save(admin);
        }
        boolean changed = false;
        if (admin.getRole() != Role.ADMIN) {
            admin.setRole(Role.ADMIN);
            changed = true;
        }
        if (!encoder.matches(adminPassword, admin.getPasswordHash())) {
            admin.setPasswordHash(encoder.encode(adminPassword));
            changed = true;
        }
        if (changed) {
            log.info("Admin account updated from environment: {}", adminEmail);
            users.save(admin);
        }
        return admin;
    }

    /** Purane code ka admin@shopease.com / Admin@12345 agar abhi bhi chal raha ho to uska password random kar do. */
    private void disableLegacyAdmin() {
        users.findByEmail(LEGACY_EMAIL)
                .filter(u -> encoder.matches(LEGACY_PASSWORD, u.getPasswordHash()))
                .ifPresent(u -> {
                    u.setPasswordHash(encoder.encode(UUID.randomUUID() + "-" + UUID.randomUUID()));
                    users.save(u);
                    log.warn("Legacy default admin password disable kar diya gaya ({}).", LEGACY_EMAIL);
                });
    }

    private void seedDemoStore(User admin) {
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