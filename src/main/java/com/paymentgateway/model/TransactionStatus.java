package com.paymentgateway.model;

public enum TransactionStatus {
    PENDING,
    APPROVED,
    DECLINED,
    REVERSED,
    SETTLED,
    FAILED,
    TIMEOUT
}
