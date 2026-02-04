package com.paymentgateway.repository;

import com.paymentgateway.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    List<AuditLog> findByCorrelationId(String correlationId);

    List<AuditLog> findByTimestampBetween(LocalDateTime start, LocalDateTime end);
}
