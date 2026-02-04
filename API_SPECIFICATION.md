# Payment Gateway API Specification

## Base URL
```
http://localhost:8080/api/v1
```

## Authentication
All endpoints require HTTP Basic Authentication.

**Credentials:**
- Merchant: `merchant` / `merchant123`
- Admin: `admin` / `admin123`

---

## Payment Operations

### 1. Authorize Payment

**Endpoint:** `POST /payments/authorize`

**Description:** Processes a payment authorization request through ISO 8583 protocol.

**Request Body:**
```json
{
  "cardNumber": "4111111111111111",
  "cvv": "123",
  "expiryDate": "1225",
  "amount": 100.00,
  "currency": "USD",
  "merchantId": "MERCHANT001",
  "terminalId": "TERM001",
  "description": "Purchase at Store XYZ"
}
```

**Field Validations:**
- `cardNumber`: 13-19 digits, must pass Luhn check
- `cvv`: 3-4 digits
- `expiryDate`: MMYY format
- `amount`: Decimal, min 0.01, max 999999.99
- `currency`: 3-letter ISO 4217 code
- `merchantId`: Required, max 100 chars
- `terminalId`: Required, max 100 chars
- `description`: Optional, max 255 chars

**Response (Success - 200 OK):**
```json
{
  "correlationId": "20250204120000-A1B2C3D4",
  "status": "APPROVED",
  "responseCode": "00",
  "responseMessage": "Approved",
  "authorizationCode": "AUTH123456",
  "amount": 100.00,
  "currency": "USD",
  "maskedCardNumber": "411111******1111",
  "timestamp": "2025-02-04T12:00:00"
}
```

**Response (Declined - 400 Bad Request):**
```json
{
  "correlationId": "20250204120000-A1B2C3D4",
  "status": "DECLINED",
  "responseCode": "05",
  "responseMessage": "Do not honor",
  "amount": 100.00,
  "currency": "USD",
  "maskedCardNumber": "411111******1111",
  "timestamp": "2025-02-04T12:00:00"
}
```

**Response Codes:**
- `00`: Approved
- `05`: Do not honor
- `14`: Invalid card number
- `51`: Insufficient funds
- `54`: Expired card
- `96`: System error

---

### 2. Reverse Payment

**Endpoint:** `POST /payments/reverse`

**Description:** Reverses a previously approved payment transaction.

**Request Body:**
```json
{
  "originalCorrelationId": "20250204120000-A1B2C3D4",
  "reason": "Customer requested cancellation"
}
```

**Field Validations:**
- `originalCorrelationId`: Required, must reference an existing approved transaction
- `reason`: Optional, max 255 chars

**Response (Success - 200 OK):**
```json
{
  "correlationId": "20250204120500-B2C3D4E5",
  "status": "APPROVED",
  "responseCode": "00",
  "responseMessage": "Reversal approved",
  "amount": 100.00,
  "currency": "USD",
  "maskedCardNumber": "411111******1111",
  "timestamp": "2025-02-04T12:05:00"
}
```

**Error Response (404 Not Found):**
```json
{
  "responseCode": "99",
  "responseMessage": "Original transaction not found",
  "status": "FAILED"
}
```

---

### 3. Get Transaction Status

**Endpoint:** `GET /payments/status/{correlationId}`

**Description:** Retrieves the current status of a transaction.

**Path Parameters:**
- `correlationId`: The unique transaction identifier

**Response (Success - 200 OK):**
```json
{
  "correlationId": "20250204120000-A1B2C3D4",
  "status": "APPROVED",
  "responseCode": "00",
  "responseMessage": "Approved",
  "authorizationCode": "AUTH123456",
  "amount": 100.00,
  "currency": "USD",
  "maskedCardNumber": "411111******1111",
  "timestamp": "2025-02-04T12:00:00"
}
```

**Error Response (404 Not Found):**
```json
{
  "correlationId": "INVALID-ID",
  "responseCode": "99",
  "responseMessage": "Transaction not found",
  "status": "FAILED"
}
```

---

## Admin Operations

### 4. Search Transactions

**Endpoint:** `GET /admin/transactions/search`

**Description:** Search transactions with optional filters.

**Query Parameters:**
- `status` (optional): Filter by transaction status
  - Values: `PENDING`, `APPROVED`, `DECLINED`, `REVERSED`, `SETTLED`, `FAILED`, `TIMEOUT`
- `startDate` (optional): Start date/time (ISO 8601 format)
- `endDate` (optional): End date/time (ISO 8601 format)
- `merchantId` (optional): Filter by merchant ID

**Example:**
```
GET /admin/transactions/search?status=APPROVED&startDate=2025-02-01T00:00:00&endDate=2025-02-04T23:59:59
```

**Response (200 OK):**
```json
[
  {
    "id": 1,
    "correlationId": "20250204120000-A1B2C3D4",
    "maskedCardNumber": "411111******1111",
    "amount": 100.00,
    "currency": "USD",
    "type": "AUTHORIZATION",
    "status": "APPROVED",
    "authorizationCode": "AUTH123456",
    "responseCode": "00",
    "responseMessage": "Approved",
    "merchantId": "MERCHANT001",
    "terminalId": "TERM001",
    "createdAt": "2025-02-04T12:00:00",
    "settledAt": null
  }
]
```

---

### 5. Get Transaction Details

**Endpoint:** `GET /admin/transactions/{correlationId}`

**Description:** Retrieve full transaction details including ISO messages.

**Path Parameters:**
- `correlationId`: The unique transaction identifier

**Response (200 OK):**
```json
{
  "id": 1,
  "correlationId": "20250204120000-A1B2C3D4",
  "maskedCardNumber": "411111******1111",
  "amount": 100.00,
  "currency": "USD",
  "type": "AUTHORIZATION",
  "status": "APPROVED",
  "authorizationCode": "AUTH123456",
  "responseCode": "00",
  "responseMessage": "Approved",
  "isoRequest": "0100...",
  "isoResponse": "0110...",
  "merchantId": "MERCHANT001",
  "terminalId": "TERM001",
  "retryCount": 0,
  "createdAt": "2025-02-04T12:00:00",
  "settledAt": null
}
```

---

### 6. Generate Settlement

**Endpoint:** `POST /admin/settlements/generate`

**Description:** Manually trigger settlement generation for a specific date.

**Query Parameters:**
- `date` (required): Settlement date (ISO 8601 date format: YYYY-MM-DD)

**Example:**
```
POST /admin/settlements/generate?date=2025-02-03
```

**Response (200 OK):**
```json
{
  "id": 1,
  "settlementDate": "2025-02-03",
  "totalTransactions": 150,
  "approvedTransactions": 140,
  "declinedTransactions": 8,
  "reversedTransactions": 2,
  "totalAmount": 15000.00,
  "approvedAmount": 14500.00,
  "reversedAmount": 500.00,
  "createdAt": "2025-02-04T01:00:00"
}
```

**Error Response (409 Conflict):**
Settlement already exists for the specified date.

---

### 7. Get Settlement

**Endpoint:** `GET /admin/settlements/{date}`

**Description:** Retrieve settlement summary for a specific date.

**Path Parameters:**
- `date`: Settlement date (ISO 8601 date format: YYYY-MM-DD)

**Example:**
```
GET /admin/settlements/2025-02-03
```

**Response (200 OK):**
```json
{
  "id": 1,
  "settlementDate": "2025-02-03",
  "totalTransactions": 150,
  "approvedTransactions": 140,
  "declinedTransactions": 8,
  "reversedTransactions": 2,
  "totalAmount": 15000.00,
  "approvedAmount": 14500.00,
  "reversedAmount": 500.00,
  "createdAt": "2025-02-04T01:00:00"
}
```

---

### 8. Get Settlements Range

**Endpoint:** `GET /admin/settlements`

**Description:** Retrieve settlements for a date range.

**Query Parameters:**
- `startDate` (required): Start date (YYYY-MM-DD)
- `endDate` (required): End date (YYYY-MM-DD)

**Example:**
```
GET /admin/settlements?startDate=2025-02-01&endDate=2025-02-03
```

**Response (200 OK):**
```json
[
  {
    "id": 1,
    "settlementDate": "2025-02-01",
    "totalTransactions": 145,
    "approvedTransactions": 135,
    "totalAmount": 14200.00,
    "approvedAmount": 13800.00,
    "createdAt": "2025-02-02T01:00:00"
  },
  {
    "id": 2,
    "settlementDate": "2025-02-02",
    "totalTransactions": 152,
    "approvedTransactions": 142,
    "totalAmount": 15400.00,
    "approvedAmount": 14900.00,
    "createdAt": "2025-02-03T01:00:00"
  }
]
```

---

### 9. Download Settlement Report

**Endpoint:** `GET /admin/reports/settlement/{date}`

**Description:** Download detailed settlement report as CSV.

**Path Parameters:**
- `date`: Settlement date (YYYY-MM-DD)

**Response (200 OK):**
- Content-Type: `text/csv`
- Content-Disposition: `attachment; filename="settlement_report_2025-02-03.csv"`

**CSV Format:**
```csv
Settlement Date,2025-02-03
Total Transactions,150
Approved Transactions,140
Declined Transactions,8
Reversed Transactions,2
Total Amount,15000.00
Approved Amount,14500.00
Reversed Amount,500.00

Correlation ID,Type,Status,Amount,Currency,Masked Card,Merchant ID,Terminal ID,Auth Code,Timestamp
20250203120000-A1B2C3D4,AUTHORIZATION,APPROVED,100.00,USD,411111******1111,MERCHANT001,TERM001,AUTH123456,2025-02-03T12:00:00
...
```

---

### 10. Download Reconciliation Report

**Endpoint:** `GET /admin/reports/reconciliation/{date}`

**Description:** Download reconciliation report comparing authorized vs settled transactions.

**Path Parameters:**
- `date`: Reconciliation date (YYYY-MM-DD)

**Response (200 OK):**
- Content-Type: `text/csv`
- Content-Disposition: `attachment; filename="reconciliation_report_2025-02-03.csv"`

**CSV Format:**
```csv
Reconciliation Report,2025-02-03
Approved but Not Settled,5
Settled Transactions,140

Approved but Not Settled Transactions:
Correlation ID,Amount,Currency,Merchant ID,Auth Code,Timestamp
20250203235900-X9Y8Z7W6,250.00,USD,MERCHANT001,AUTH789012,2025-02-03T23:59:00
...

Settled Transactions:
Correlation ID,Amount,Currency,Merchant ID,Auth Code,Settled At
20250203120000-A1B2C3D4,100.00,USD,MERCHANT001,AUTH123456,2025-02-04T01:00:00
...
```

---

## Error Responses

### Standard Error Format

```json
{
  "timestamp": "2025-02-04T12:00:00",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/v1/payments/authorize"
}
```

### HTTP Status Codes

- `200 OK`: Request successful
- `400 Bad Request`: Invalid request data or validation failure
- `401 Unauthorized`: Authentication required or failed
- `403 Forbidden`: Insufficient permissions
- `404 Not Found`: Resource not found
- `409 Conflict`: Resource already exists (e.g., duplicate settlement)
- `500 Internal Server Error`: Server-side error

---

## Rate Limiting

Current implementation does not include rate limiting. For production:
- Implement rate limiting per merchant/terminal
- Suggested: 100 requests per minute per merchant
- Use Spring Cloud Gateway or API Gateway solution

---

## Testing

Use the interactive Swagger UI for testing:
```
http://localhost:8080/swagger-ui.html
```

Or use curl examples from the README.md file.
