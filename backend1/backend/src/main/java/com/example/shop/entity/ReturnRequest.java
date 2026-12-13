package com.example.shop.entity;

import jakarta.persistence.*;
import lombok.*;

/** Ek order par ek hi return/replacement request. */
@Entity
@Table(name = "return_requests")
@Getter @Setter @NoArgsConstructor
public class ReturnRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private Long orderId;
    @Column(nullable = false, length = 20)
    private String type;    // RETURN ya REPLACEMENT
    @Column(nullable = false, length = 500)
    private String reason;
    @Column(nullable = false, length = 20)
    private String status;  // REQUESTED, APPROVED, REJECTED, COMPLETED
    @Column(length = 300)
    private String note;    // seller ka jawab
}
