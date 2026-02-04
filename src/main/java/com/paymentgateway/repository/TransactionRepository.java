package com.paymentgateway.repository;

import com.paymentgateway.model.Transaction;
import com.paymentgateway.model.TransactionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    Optional<Transaction> findByCorrelationId(String correlationId);

    List<Transaction> findByStatusAndCreatedAtBetween(
        TransactionStatus status,
        LocalDateTime start,
        LocalDateTime end
    );

    List<Transaction> findByCreatedAtBetween(LocalDateTime start, LocalDateTime end);

    @Query("SELECT t FROM Transaction t WHERE " +
           "(:status IS NULL OR t.status = :status) AND " +
           "(:startDate IS NULL OR t.createdAt >= :startDate) AND " +
           "(:endDate IS NULL OR t.createdAt <= :endDate) AND " +
           "(:merchantId IS NULL OR t.merchantId = :merchantId)")
    List<Transaction> searchTransactions(
        @Param("status") TransactionStatus status,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate,
        @Param("merchantId") String merchantId
    );

    @Query("SELECT COUNT(t) FROM Transaction t WHERE t.status = :status AND DATE(t.createdAt) = DATE(:date)")
    Long countByStatusAndDate(
        @Param("status") TransactionStatus status,
        @Param("date") LocalDateTime date
    );
}
