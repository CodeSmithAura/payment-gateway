package com.paymentgateway.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "transactions", indexes = {
    @Index(name = "idx_correlation_id", columnList = "correlationId"),
    @Index(name = "idx_status", columnList = "status"),
    @Index(name = "idx_created_at", columnList = "createdAt"),
    @Index(name = "idx_card_number", columnList = "maskedCardNumber")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false, length = 50)
    private String correlationId;

    @Column(nullable = false, length = 20)
    private String maskedCardNumber;

    @Column(nullable = false, precision = 15, scale = 2)
    private BigDecimal amount;

    @Column(length = 3)
    private String currency;

    @Column(length = 50)
    @Enumerated(EnumType.STRING)
    private TransactionType type;

    @Column(length = 50)
    @Enumerated(EnumType.STRING)
    private TransactionStatus status;

    @Column(length = 50)
    private String authorizationCode;

    @Column(length = 10)
    private String responseCode;

    @Column(length = 255)
    private String responseMessage;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String isoRequest;

    @Lob
    @Column(columnDefinition = "TEXT")
    private String isoResponse;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column
    private LocalDateTime settledAt;

    @Column(length = 100)
    private String merchantId;

    @Column(length = 100)
    private String terminalId;

    @Column
    private Integer retryCount;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        retryCount = 0;
    }
}
