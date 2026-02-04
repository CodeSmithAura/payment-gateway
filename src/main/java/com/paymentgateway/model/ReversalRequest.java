package com.paymentgateway.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReversalRequest {

    @NotBlank(message = "Original correlation ID is required")
    private String originalCorrelationId;

    @Size(max = 255, message = "Reason too long")
    private String reason;
}
