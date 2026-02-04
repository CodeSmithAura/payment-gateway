package com.paymentgateway.service;

import com.paymentgateway.iso8583.AcquirerClient;
import com.paymentgateway.iso8583.ISO8583MessageBuilder;
import com.paymentgateway.model.*;
import com.paymentgateway.repository.AuditLogRepository;
import com.paymentgateway.repository.TransactionRepository;
import com.paymentgateway.util.CardMaskingUtil;
import com.paymentgateway.util.CorrelationIdGenerator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jpos.iso.ISOException;
import org.jpos.iso.ISOMsg;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final TransactionRepository transactionRepository;
    private final AuditLogRepository auditLogRepository;
    private final ISO8583MessageBuilder messageBuilder;
    private final AcquirerClient acquirerClient;
    private final CardMaskingUtil cardMaskingUtil;
    private final CorrelationIdGenerator correlationIdGenerator;

    @Transactional
    public PaymentResponse authorizePayment(PaymentAuthorizationRequest request) {
        String correlationId = correlationIdGenerator.generate();
        
        log.info("Processing authorization request. Correlation ID: {}", correlationId);
        
        // Create audit log
        createAuditLog(correlationId, "AUTHORIZATION_REQUEST", "INITIATED", 
                      "Authorization request received");

        // Validate card number
        if (!cardMaskingUtil.isValidCardNumber(request.getCardNumber())) {
            log.warn("Invalid card number. Correlation ID: {}", correlationId);
            return createErrorResponse(correlationId, request, "05", "Invalid card number");
        }

        // Create transaction record
        Transaction transaction = Transaction.builder()
                .correlationId(correlationId)
                .maskedCardNumber(cardMaskingUtil.maskCardNumber(request.getCardNumber()))
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .type(TransactionType.AUTHORIZATION)
                .status(TransactionStatus.PENDING)
                .merchantId(request.getMerchantId())
                .terminalId(request.getTerminalId())
                .build();
        
        transaction = transactionRepository.save(transaction);

        try {
            // Build ISO 8583 message
            String amountInCents = String.valueOf(request.getAmount().multiply(BigDecimal.valueOf(100)).longValue());
            ISOMsg isoRequest = messageBuilder.buildAuthorizationRequest(
                correlationId,
                request.getCardNumber(),
                amountInCents,
                request.getCurrency(),
                request.getMerchantId(),
                request.getTerminalId()
            );

            // Store ISO request
            transaction.setIsoRequest(isoRequest.toString());
            transactionRepository.save(transaction);

            // Send to acquirer
            ISOMsg isoResponse = acquirerClient.sendMessage(isoRequest, correlationId);

            // Store ISO response
            transaction.setIsoResponse(isoResponse.toString());

            // Parse response
            String responseCode = messageBuilder.getResponseCode(isoResponse);
            String authCode = messageBuilder.getAuthorizationCode(isoResponse);

            transaction.setResponseCode(responseCode);
            transaction.setAuthorizationCode(authCode);

            // Determine status based on response code
            if ("00".equals(responseCode)) {
                transaction.setStatus(TransactionStatus.APPROVED);
                transaction.setResponseMessage("Approved");
                createAuditLog(correlationId, "AUTHORIZATION_REQUEST", "APPROVED", 
                              "Transaction approved. Auth code: " + authCode);
            } else {
                transaction.setStatus(TransactionStatus.DECLINED);
                transaction.setResponseMessage(getResponseMessage(responseCode));
                createAuditLog(correlationId, "AUTHORIZATION_REQUEST", "DECLINED", 
                              "Transaction declined. Response code: " + responseCode);
            }

            transactionRepository.save(transaction);

            return buildPaymentResponse(transaction);

        } catch (ISOException | IOException e) {
            log.error("Error processing authorization. Correlation ID: {}", correlationId, e);
            transaction.setStatus(TransactionStatus.FAILED);
            transaction.setResponseCode("96");
            transaction.setResponseMessage("System error");
            transactionRepository.save(transaction);

            createAuditLog(correlationId, "AUTHORIZATION_REQUEST", "FAILED", 
                          "Error: " + e.getMessage());

            return buildPaymentResponse(transaction);
        }
    }

    @Transactional
    public PaymentResponse reversePayment(ReversalRequest request) {
        String correlationId = correlationIdGenerator.generate();
        
        log.info("Processing reversal request. Original Correlation ID: {}", 
                request.getOriginalCorrelationId());

        createAuditLog(correlationId, "REVERSAL_REQUEST", "INITIATED", 
                      "Reversal for: " + request.getOriginalCorrelationId());

        // Find original transaction
        Transaction originalTx = transactionRepository
                .findByCorrelationId(request.getOriginalCorrelationId())
                .orElseThrow(() -> new IllegalArgumentException("Original transaction not found"));

        if (originalTx.getStatus() != TransactionStatus.APPROVED) {
            throw new IllegalStateException("Can only reverse approved transactions");
        }

        // Create reversal transaction
        Transaction reversalTx = Transaction.builder()
                .correlationId(correlationId)
                .maskedCardNumber(originalTx.getMaskedCardNumber())
                .amount(originalTx.getAmount())
                .currency(originalTx.getCurrency())
                .type(TransactionType.REVERSAL)
                .status(TransactionStatus.PENDING)
                .merchantId(originalTx.getMerchantId())
                .terminalId(originalTx.getTerminalId())
                .build();

        reversalTx = transactionRepository.save(reversalTx);

        try {
            // Build reversal ISO message
            String amountInCents = String.valueOf(originalTx.getAmount().multiply(BigDecimal.valueOf(100)).longValue());
            ISOMsg isoRequest = messageBuilder.buildReversalRequest(
                correlationId,
                extractStan(originalTx.getIsoRequest()),
                amountInCents,
                originalTx.getAuthorizationCode()
            );

            reversalTx.setIsoRequest(isoRequest.toString());
            transactionRepository.save(reversalTx);

            // Send to acquirer
            ISOMsg isoResponse = acquirerClient.sendMessage(isoRequest, correlationId);

            reversalTx.setIsoResponse(isoResponse.toString());

            String responseCode = messageBuilder.getResponseCode(isoResponse);
            reversalTx.setResponseCode(responseCode);

            if ("00".equals(responseCode)) {
                reversalTx.setStatus(TransactionStatus.APPROVED);
                reversalTx.setResponseMessage("Reversal approved");
                
                // Update original transaction
                originalTx.setStatus(TransactionStatus.REVERSED);
                transactionRepository.save(originalTx);

                createAuditLog(correlationId, "REVERSAL_REQUEST", "APPROVED", 
                              "Reversal approved");
            } else {
                reversalTx.setStatus(TransactionStatus.DECLINED);
                reversalTx.setResponseMessage(getResponseMessage(responseCode));
                createAuditLog(correlationId, "REVERSAL_REQUEST", "DECLINED", 
                              "Reversal declined. Response code: " + responseCode);
            }

            transactionRepository.save(reversalTx);

            return buildPaymentResponse(reversalTx);

        } catch (ISOException | IOException e) {
            log.error("Error processing reversal. Correlation ID: {}", correlationId, e);
            reversalTx.setStatus(TransactionStatus.FAILED);
            reversalTx.setResponseCode("96");
            reversalTx.setResponseMessage("System error");
            transactionRepository.save(reversalTx);

            createAuditLog(correlationId, "REVERSAL_REQUEST", "FAILED", 
                          "Error: " + e.getMessage());

            return buildPaymentResponse(reversalTx);
        }
    }

    public PaymentResponse getTransactionStatus(String correlationId) {
        Transaction transaction = transactionRepository
                .findByCorrelationId(correlationId)
                .orElseThrow(() -> new IllegalArgumentException("Transaction not found"));

        return buildPaymentResponse(transaction);
    }

    private PaymentResponse buildPaymentResponse(Transaction transaction) {
        return PaymentResponse.builder()
                .correlationId(transaction.getCorrelationId())
                .status(transaction.getStatus())
                .responseCode(transaction.getResponseCode())
                .responseMessage(transaction.getResponseMessage())
                .authorizationCode(transaction.getAuthorizationCode())
                .amount(transaction.getAmount())
                .currency(transaction.getCurrency())
                .maskedCardNumber(transaction.getMaskedCardNumber())
                .timestamp(transaction.getCreatedAt())
                .build();
    }

    private PaymentResponse createErrorResponse(String correlationId, 
                                               PaymentAuthorizationRequest request,
                                               String code, String message) {
        Transaction transaction = Transaction.builder()
                .correlationId(correlationId)
                .maskedCardNumber("****")
                .amount(request.getAmount())
                .currency(request.getCurrency())
                .type(TransactionType.AUTHORIZATION)
                .status(TransactionStatus.DECLINED)
                .responseCode(code)
                .responseMessage(message)
                .merchantId(request.getMerchantId())
                .terminalId(request.getTerminalId())
                .build();

        transactionRepository.save(transaction);
        createAuditLog(correlationId, "AUTHORIZATION_REQUEST", "DECLINED", message);

        return buildPaymentResponse(transaction);
    }

    private void createAuditLog(String correlationId, String action, String status, String details) {
        AuditLog auditLog = AuditLog.builder()
                .correlationId(correlationId)
                .action(action)
                .status(status)
                .details(details)
                .userId("SYSTEM")
                .build();
        
        auditLogRepository.save(auditLog);
    }

    private String extractStan(String isoRequest) {
        // Simple extraction - in production, parse the ISO message properly
        return "123456";
    }

    private String getResponseMessage(String responseCode) {
        return switch (responseCode) {
            case "00" -> "Approved";
            case "05" -> "Do not honor";
            case "14" -> "Invalid card number";
            case "51" -> "Insufficient funds";
            case "54" -> "Expired card";
            case "96" -> "System error";
            default -> "Transaction declined";
        };
    }
}
