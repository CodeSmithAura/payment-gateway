package com.paymentgateway.controller;

import com.paymentgateway.model.*;
import com.paymentgateway.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@Validated
@Tag(name = "Payment Operations", description = "APIs for payment authorization, reversal, and status inquiry")
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/authorize")
    @Operation(summary = "Authorize Payment", 
               description = "Processes a payment authorization request via ISO 8583")
    public ResponseEntity<PaymentResponse> authorizePayment(
            @Valid @RequestBody PaymentAuthorizationRequest request) {
        
        PaymentResponse response = paymentService.authorizePayment(request);
        
        HttpStatus status = response.getStatus() == TransactionStatus.APPROVED 
                ? HttpStatus.OK 
                : HttpStatus.BAD_REQUEST;
        
        return ResponseEntity.status(status).body(response);
    }

    @PostMapping("/reverse")
    @Operation(summary = "Reverse Payment", 
               description = "Reverses a previously approved payment transaction")
    public ResponseEntity<PaymentResponse> reversePayment(
            @Valid @RequestBody ReversalRequest request) {
        
        try {
            PaymentResponse response = paymentService.reversePayment(request);
            
            HttpStatus status = response.getStatus() == TransactionStatus.APPROVED 
                    ? HttpStatus.OK 
                    : HttpStatus.BAD_REQUEST;
            
            return ResponseEntity.status(status).body(response);
            
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(PaymentResponse.builder()
                            .responseCode("99")
                            .responseMessage(e.getMessage())
                            .status(TransactionStatus.FAILED)
                            .build());
        }
    }

    @GetMapping("/status/{correlationId}")
    @Operation(summary = "Get Transaction Status", 
               description = "Retrieves the current status of a transaction")
    public ResponseEntity<PaymentResponse> getTransactionStatus(
            @PathVariable String correlationId) {
        
        try {
            PaymentResponse response = paymentService.getTransactionStatus(correlationId);
            return ResponseEntity.ok(response);
            
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(PaymentResponse.builder()
                            .correlationId(correlationId)
                            .responseCode("99")
                            .responseMessage("Transaction not found")
                            .status(TransactionStatus.FAILED)
                            .build());
        }
    }
}
