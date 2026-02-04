# Database Schema

## Overview
The payment gateway uses PostgreSQL as its primary database. The schema is automatically created by Hibernate based on JPA entity annotations.

## Tables

### 1. transactions
Primary table for storing all payment transaction records.

| Column | Type | Description |
|--------|------|-------------|
| id | BIGINT | Primary key (auto-increment) |
| correlation_id | VARCHAR(50) | Unique transaction identifier (UNIQUE, NOT NULL) |
| masked_card_number | VARCHAR(20) | Masked card number (PCI compliant) |
| amount | DECIMAL(15,2) | Transaction amount |
| currency | VARCHAR(3) | ISO 4217 currency code |
| type | VARCHAR(50) | Transaction type (AUTHORIZATION, REVERSAL, etc.) |
| status | VARCHAR(50) | Current status (PENDING, APPROVED, DECLINED, etc.) |
| authorization_code | VARCHAR(50) | Authorization code from acquirer |
| response_code | VARCHAR(10) | ISO 8583 response code |
| response_message | VARCHAR(255) | Human-readable response message |
| iso_request | TEXT | Full ISO 8583 request message |
| iso_response | TEXT | Full ISO 8583 response message |
| created_at | TIMESTAMP | Transaction creation timestamp (NOT NULL) |
| settled_at | TIMESTAMP | Settlement timestamp |
| merchant_id | VARCHAR(100) | Merchant identifier |
| terminal_id | VARCHAR(100) | Terminal identifier |
| retry_count | INTEGER | Number of retry attempts |

**Indexes:**
- idx_correlation_id (correlation_id)
- idx_status (status)
- idx_created_at (created_at)
- idx_card_number (masked_card_number)

### 2. audit_logs
Comprehensive audit trail for compliance and troubleshooting.

| Column | Type | Description |
|--------|------|-------------|
| id | BIGINT | Primary key (auto-increment) |
| correlation_id | VARCHAR(50) | Related transaction correlation ID (NOT NULL) |
| action | VARCHAR(50) | Action performed (NOT NULL) |
| status | VARCHAR(50) | Action outcome (NOT NULL) |
| details | TEXT | Detailed information about the action |
| user_id | VARCHAR(100) | User who performed the action |
| ip_address | VARCHAR(45) | IP address of the request |
| timestamp | TIMESTAMP | When the action occurred (NOT NULL) |

**Indexes:**
- idx_audit_correlation (correlation_id)
- idx_audit_timestamp (timestamp)

### 3. settlements
Daily settlement summaries.

| Column | Type | Description |
|--------|------|-------------|
| id | BIGINT | Primary key (auto-increment) |
| settlement_date | DATE | Settlement date (UNIQUE, NOT NULL) |
| total_transactions | INTEGER | Total number of transactions (NOT NULL) |
| approved_transactions | INTEGER | Number of approved transactions (NOT NULL) |
| declined_transactions | INTEGER | Number of declined transactions (NOT NULL) |
| reversed_transactions | INTEGER | Number of reversed transactions (NOT NULL) |
| total_amount | DECIMAL(15,2) | Total transaction amount (NOT NULL) |
| approved_amount | DECIMAL(15,2) | Total approved amount (NOT NULL) |
| reversed_amount | DECIMAL(15,2) | Total reversed amount (NOT NULL) |
| created_at | TIMESTAMP | Settlement creation timestamp (NOT NULL) |

**Indexes:**
- idx_settlement_date (settlement_date)

## Relationships

- `audit_logs.correlation_id` references `transactions.correlation_id` (logical, not enforced)
- Settlement aggregates data from transactions by date

## Initial Setup

The schema is created automatically when the application starts. To create the database manually:

```sql
CREATE DATABASE payment_gateway;
```

## Migration Strategy

For production deployments, consider using Flyway or Liquibase for versioned schema migrations.
Set `spring.jpa.hibernate.ddl-auto=validate` in production and manage schema changes explicitly.
