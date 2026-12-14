package com.example.shop.controller;

import com.example.shop.entity.AuditLog;
import com.example.shop.repository.AuditLogRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Sirf padhne ke liye: log badalne ya mitane ka koi endpoint nahi hai. */
@RestController
public class AuditController {
    private final AuditLogRepository logs;

    public AuditController(AuditLogRepository logs) {
        this.logs = logs;
    }

    @GetMapping("/api/admin/audit")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AuditLog> latest() {
        return logs.findTop200ByOrderByIdDesc();
    }
}
