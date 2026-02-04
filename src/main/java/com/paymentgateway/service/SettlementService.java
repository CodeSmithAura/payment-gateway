package com.paymentgateway.service;

import com.paymentgateway.model.Settlement;
import com.paymentgateway.model.Transaction;
import com.paymentgateway.model.TransactionStatus;
import com.paymentgateway.repository.SettlementRepository;
import com.paymentgateway.repository.TransactionRepository;
import com.opencsv.CSVWriter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SettlementService {

    private final TransactionRepository transactionRepository;
    private final SettlementRepository settlementRepository;

    /**
     * Runs daily at 1 AM to generate settlement
     */
    @Scheduled(cron = "0 0 1 * * *")
    @Transactional
    public void generateDailySettlement() {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        log.info("Generating settlement for date: {}", yesterday);
        
        generateSettlement(yesterday);
    }

    @Transactional
    public Settlement generateSettlement(LocalDate date) {
        // Check if settlement already exists
        if (settlementRepository.findBySettlementDate(date).isPresent()) {
            log.warn("Settlement already exists for date: {}", date);
            throw new IllegalStateException("Settlement already exists for this date");
        }

        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime endOfDay = date.atTime(LocalTime.MAX);

        // Get all transactions for the date
        List<Transaction> transactions = transactionRepository
                .findByCreatedAtBetween(startOfDay, endOfDay);

        // Calculate statistics
        int totalTransactions = transactions.size();
        int approvedCount = 0;
        int declinedCount = 0;
        int reversedCount = 0;
        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal approvedAmount = BigDecimal.ZERO;
        BigDecimal reversedAmount = BigDecimal.ZERO;

        for (Transaction tx : transactions) {
            totalAmount = totalAmount.add(tx.getAmount());
            
            switch (tx.getStatus()) {
                case APPROVED -> {
                    approvedCount++;
                    approvedAmount = approvedAmount.add(tx.getAmount());
                }
                case DECLINED -> declinedCount++;
                case REVERSED -> {
                    reversedCount++;
                    reversedAmount = reversedAmount.add(tx.getAmount());
                }
            }
        }

        // Create settlement record
        Settlement settlement = Settlement.builder()
                .settlementDate(date)
                .totalTransactions(totalTransactions)
                .approvedTransactions(approvedCount)
                .declinedTransactions(declinedCount)
                .reversedTransactions(reversedCount)
                .totalAmount(totalAmount)
                .approvedAmount(approvedAmount)
                .reversedAmount(reversedAmount)
                .build();

        settlement = settlementRepository.save(settlement);

        // Mark approved transactions as settled
        transactions.stream()
                .filter(tx -> tx.getStatus() == TransactionStatus.APPROVED)
                .forEach(tx -> {
                    tx.setStatus(TransactionStatus.SETTLED);
                    tx.setSettledAt(LocalDateTime.now());
                });
        
        transactionRepository.saveAll(transactions);

        log.info("Settlement generated for date: {}. Total transactions: {}, Approved amount: {}", 
                date, totalTransactions, approvedAmount);

        return settlement;
    }

    public Settlement getSettlement(LocalDate date) {
        return settlementRepository.findBySettlementDate(date)
                .orElseThrow(() -> new IllegalArgumentException("Settlement not found for date: " + date));
    }

    public List<Settlement> getSettlements(LocalDate startDate, LocalDate endDate) {
        return settlementRepository.findBySettlementDateBetween(startDate, endDate);
    }

    public byte[] generateSettlementReport(LocalDate date) throws IOException {
        Settlement settlement = getSettlement(date);
        
        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime endOfDay = date.atTime(LocalTime.MAX);
        List<Transaction> transactions = transactionRepository
                .findByCreatedAtBetween(startOfDay, endOfDay);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        CSVWriter writer = new CSVWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));

        // Write header
        writer.writeNext(new String[]{
            "Settlement Date", date.toString()
        });
        writer.writeNext(new String[]{
            "Total Transactions", String.valueOf(settlement.getTotalTransactions())
        });
        writer.writeNext(new String[]{
            "Approved Transactions", String.valueOf(settlement.getApprovedTransactions())
        });
        writer.writeNext(new String[]{
            "Declined Transactions", String.valueOf(settlement.getDeclinedTransactions())
        });
        writer.writeNext(new String[]{
            "Reversed Transactions", String.valueOf(settlement.getReversedTransactions())
        });
        writer.writeNext(new String[]{
            "Total Amount", settlement.getTotalAmount().toString()
        });
        writer.writeNext(new String[]{
            "Approved Amount", settlement.getApprovedAmount().toString()
        });
        writer.writeNext(new String[]{
            "Reversed Amount", settlement.getReversedAmount().toString()
        });
        writer.writeNext(new String[]{}); // Empty line

        // Transaction details
        writer.writeNext(new String[]{
            "Correlation ID", "Type", "Status", "Amount", "Currency", 
            "Masked Card", "Merchant ID", "Terminal ID", "Auth Code", "Timestamp"
        });

        for (Transaction tx : transactions) {
            writer.writeNext(new String[]{
                tx.getCorrelationId(),
                tx.getType().toString(),
                tx.getStatus().toString(),
                tx.getAmount().toString(),
                tx.getCurrency(),
                tx.getMaskedCardNumber(),
                tx.getMerchantId(),
                tx.getTerminalId(),
                tx.getAuthorizationCode() != null ? tx.getAuthorizationCode() : "",
                tx.getCreatedAt().toString()
            });
        }

        writer.close();
        return outputStream.toByteArray();
    }

    public byte[] generateReconciliationReport(LocalDate date) throws IOException {
        LocalDateTime startOfDay = date.atStartOfDay();
        LocalDateTime endOfDay = date.atTime(LocalTime.MAX);
        
        List<Transaction> approvedTxs = transactionRepository
                .findByStatusAndCreatedAtBetween(TransactionStatus.APPROVED, startOfDay, endOfDay);
        
        List<Transaction> settledTxs = transactionRepository
                .findByStatusAndCreatedAtBetween(TransactionStatus.SETTLED, startOfDay, endOfDay);

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        CSVWriter writer = new CSVWriter(new OutputStreamWriter(outputStream, StandardCharsets.UTF_8));

        // Header
        writer.writeNext(new String[]{
            "Reconciliation Report", date.toString()
        });
        writer.writeNext(new String[]{
            "Approved but Not Settled", String.valueOf(approvedTxs.size())
        });
        writer.writeNext(new String[]{
            "Settled Transactions", String.valueOf(settledTxs.size())
        });
        writer.writeNext(new String[]{}); // Empty line

        // Approved but not settled
        if (!approvedTxs.isEmpty()) {
            writer.writeNext(new String[]{"Approved but Not Settled Transactions:"});
            writer.writeNext(new String[]{
                "Correlation ID", "Amount", "Currency", "Merchant ID", 
                "Auth Code", "Timestamp"
            });

            for (Transaction tx : approvedTxs) {
                writer.writeNext(new String[]{
                    tx.getCorrelationId(),
                    tx.getAmount().toString(),
                    tx.getCurrency(),
                    tx.getMerchantId(),
                    tx.getAuthorizationCode(),
                    tx.getCreatedAt().toString()
                });
            }
            writer.writeNext(new String[]{}); // Empty line
        }

        // Settled transactions
        writer.writeNext(new String[]{"Settled Transactions:"});
        writer.writeNext(new String[]{
            "Correlation ID", "Amount", "Currency", "Merchant ID", 
            "Auth Code", "Settled At"
        });

        for (Transaction tx : settledTxs) {
            writer.writeNext(new String[]{
                tx.getCorrelationId(),
                tx.getAmount().toString(),
                tx.getCurrency(),
                tx.getMerchantId(),
                tx.getAuthorizationCode(),
                tx.getSettledAt() != null ? tx.getSettledAt().toString() : ""
            });
        }

        writer.close();
        return outputStream.toByteArray();
    }
}
