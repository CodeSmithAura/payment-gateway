package com.paymentgateway.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PaymentResponse {

    private String correlationId;
    private TransactionStatus status;
    private String responseCode;
    private String responseMessage;
    private String authorizationCode;
    private BigDecimal amount;
    private String currency;
    private String maskedCardNumber;
    private LocalDateTime timestamp;
}
