package com.paymentgateway.controller;

import com.paymentgateway.model.Settlement;
import com.paymentgateway.model.Transaction;
import com.paymentgateway.model.TransactionStatus;
import com.paymentgateway.repository.TransactionRepository;
import com.paymentgateway.service.SettlementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
@Tag(name = "Admin Operations", description = "Administrative APIs for transaction management and reporting")
public class AdminController {

    private final TransactionRepository transactionRepository;
    private final SettlementService settlementService;

    @GetMapping("/transactions/search")
    @Operation(summary = "Search Transactions", 
               description = "Search transactions with optional filters")
    public ResponseEntity<List<Transaction>> searchTransactions(
            @RequestParam(required = false) TransactionStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime endDate,
            @RequestParam(required = false) String merchantId) {
        
        List<Transaction> transactions = transactionRepository.searchTransactions(
                status, startDate, endDate, merchantId);
        
        return ResponseEntity.ok(transactions);
    }

    @GetMapping("/transactions/{correlationId}")
    @Operation(summary = "Get Transaction Details", 
               description = "Retrieve full transaction details by correlation ID")
    public ResponseEntity<Transaction> getTransaction(@PathVariable String correlationId) {
        return transactionRepository.findByCorrelationId(correlationId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping("/settlements/generate")
    @Operation(summary = "Generate Settlement", 
               description = "Manually trigger settlement generation for a specific date")
    public ResponseEntity<Settlement> generateSettlement(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        
        try {
            Settlement settlement = settlementService.generateSettlement(date);
            return ResponseEntity.ok(settlement);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
    }

    @GetMapping("/settlements/{date}")
    @Operation(summary = "Get Settlement", 
               description = "Retrieve settlement summary for a specific date")
    public ResponseEntity<Settlement> getSettlement(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        
        try {
            Settlement settlement = settlementService.getSettlement(date);
            return ResponseEntity.ok(settlement);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/settlements")
    @Operation(summary = "Get Settlements", 
               description = "Retrieve settlements for a date range")
    public ResponseEntity<List<Settlement>> getSettlements(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        
        List<Settlement> settlements = settlementService.getSettlements(startDate, endDate);
        return ResponseEntity.ok(settlements);
    }

    @GetMapping("/reports/settlement/{date}")
    @Operation(summary = "Download Settlement Report", 
               description = "Download detailed settlement report as CSV")
    public ResponseEntity<byte[]> downloadSettlementReport(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        
        try {
            byte[] report = settlementService.generateSettlementReport(date);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("text/csv"));
            headers.setContentDispositionFormData("attachment", 
                    "settlement_report_" + date + ".csv");
            
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(report);
                    
        } catch (IllegalArgumentException e) {
            return ResponseEntity.notFound().build();
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/reports/reconciliation/{date}")
    @Operation(summary = "Download Reconciliation Report", 
               description = "Download reconciliation report as CSV")
    public ResponseEntity<byte[]> downloadReconciliationReport(
            @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        
        try {
            byte[] report = settlementService.generateReconciliationReport(date);
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.parseMediaType("text/csv"));
            headers.setContentDispositionFormData("attachment", 
                    "reconciliation_report_" + date + ".csv");
            
            return ResponseEntity.ok()
                    .headers(headers)
                    .body(report);
                    
        } catch (IOException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
