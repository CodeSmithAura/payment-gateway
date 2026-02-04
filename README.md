# Payment Gateway MVP

A production-ready payment gateway built with Java and Spring Boot that connects to payment acquirers via ISO 8583 protocol. Features include payment authorization, reversals, settlement, reconciliation, and comprehensive audit logging.

## Features

✅ **Payment Processing**
- Credit/debit card authorization via ISO 8583
- Payment reversals
- Transaction status inquiry
- Request/response validation
- Comprehensive error handling

✅ **ISO 8583 Integration**
- Message packing and unpacking using jPOS
- TCP socket connectivity with timeouts and retries
- Correlation ID tracking for request/response matching
- Support for authorization (0100) and reversal (0400) messages

✅ **Data Management**
- PostgreSQL database for transaction storage
- Full ISO message logging for troubleshooting
- Audit trail for compliance (PCI-DSS aware)
- Secure handling of sensitive payment data

✅ **Settlement & Reconciliation**
- Automated daily settlement generation
- Reconciliation reports (CSV format)
- Match authorized vs settled transactions
- Downloadable reports via REST API

✅ **Admin Features**
- Transaction search with filters
- Date range queries
- Status-based filtering
- Settlement and reconciliation report downloads

## Technology Stack

- **Java 21** - Programming language
- **Spring Boot 3.2.1** - Application framework
- **Spring Data JPA** - Data access layer
- **PostgreSQL** - Primary database
- **jPOS 2.1.8** - ISO 8583 library
- **SpringDoc OpenAPI** - API documentation (Swagger)
- **Docker** - Containerization
- **Maven** - Build tool

## Project Structure

```
payment-gateway/
├── src/
│   ├── main/
│   │   ├── java/com/paymentgateway/
│   │   │   ├── controller/          # REST API controllers
│   │   │   ├── service/             # Business logic
│   │   │   ├── model/               # Domain entities and DTOs
│   │   │   ├── repository/          # Data access layer
│   │   │   ├── iso8583/             # ISO 8583 integration
│   │   │   ├── config/              # Spring configuration
│   │   │   ├── util/                # Utility classes
│   │   │   └── security/            # Security configuration
│   │   └── resources/
│   │       ├── application.yml      # Application configuration
│   │       └── iso8583.xml          # ISO 8583 packager config
│   └── test/                        # Unit tests
├── docker/
├── pom.xml                          # Maven dependencies
├── Dockerfile                       # Docker build configuration
├── docker-compose.yml               # Docker Compose setup
└── README.md                        # This file
```

## Quick Start

### Prerequisites

- Java 21 or higher
- Maven 3.8+
- Docker and Docker Compose (for containerized deployment)
- PostgreSQL 16 (if running locally)

### Option 1: Docker Compose (Recommended)

This is the easiest way to get started. It runs everything in containers.

```bash
# Build and start all services
docker-compose up -d

# Check logs
docker-compose logs -f payment-gateway

# Stop services
docker-compose down
```

The application will be available at:
- API: http://localhost:8080
- Swagger UI: http://localhost:8080/swagger-ui.html

### Option 2: Local Development

1. **Start PostgreSQL**
```bash
docker run -d \
  --name payment-gateway-db \
  -e POSTGRES_DB=payment_gateway \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_PASSWORD=postgres \
  -p 5432:5432 \
  postgres:16-alpine
```

2. **Build the application**
```bash
mvn clean package
```

3. **Run the application**
```bash
java -jar target/payment-gateway-mvp-1.0.0-SNAPSHOT.jar
```

Or using Maven:
```bash
mvn spring-boot:run
```

## API Documentation

### Authentication

All API endpoints require HTTP Basic Authentication:

- **Merchant User**: `merchant` / `merchant123` (for payment operations)
- **Admin User**: `admin` / `admin123` (for admin operations)

### Payment APIs

#### 1. Authorize Payment

```bash
POST /api/v1/payments/authorize

curl -X POST http://localhost:8080/api/v1/payments/authorize \
  -u merchant:merchant123 \
  -H "Content-Type: application/json" \
  -d '{
    "cardNumber": "4111111111111111",
    "cvv": "123",
    "expiryDate": "1225",
    "amount": 100.00,
    "currency": "USD",
    "merchantId": "MERCHANT001",
    "terminalId": "TERM001",
    "description": "Test payment"
  }'
```

**Response:**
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

#### 2. Reverse Payment

```bash
POST /api/v1/payments/reverse

curl -X POST http://localhost:8080/api/v1/payments/reverse \
  -u merchant:merchant123 \
  -H "Content-Type: application/json" \
  -d '{
    "originalCorrelationId": "20250204120000-A1B2C3D4",
    "reason": "Customer requested cancellation"
  }'
```

#### 3. Get Transaction Status

```bash
GET /api/v1/payments/status/{correlationId}

curl -X GET http://localhost:8080/api/v1/payments/status/20250204120000-A1B2C3D4 \
  -u merchant:merchant123
```

### Admin APIs

#### 1. Search Transactions

```bash
GET /api/v1/admin/transactions/search

curl -X GET "http://localhost:8080/api/v1/admin/transactions/search?status=APPROVED&startDate=2025-02-01T00:00:00&endDate=2025-02-04T23:59:59" \
  -u admin:admin123
```

**Query Parameters:**
- `status` - Transaction status (PENDING, APPROVED, DECLINED, REVERSED, SETTLED, FAILED)
- `startDate` - Start date/time (ISO 8601 format)
- `endDate` - End date/time (ISO 8601 format)
- `merchantId` - Filter by merchant

#### 2. Generate Settlement

```bash
POST /api/v1/admin/settlements/generate?date=2025-02-03

curl -X POST "http://localhost:8080/api/v1/admin/settlements/generate?date=2025-02-03" \
  -u admin:admin123
```

#### 3. Download Settlement Report

```bash
GET /api/v1/admin/reports/settlement/{date}

curl -X GET "http://localhost:8080/api/v1/admin/reports/settlement/2025-02-03" \
  -u admin:admin123 \
  -o settlement_report_2025-02-03.csv
```

#### 4. Download Reconciliation Report

```bash
GET /api/v1/admin/reports/reconciliation/{date}

curl -X GET "http://localhost:8080/api/v1/admin/reports/reconciliation/2025-02-03" \
  -u admin:admin123 \
  -o reconciliation_report_2025-02-03.csv
```

## Configuration

Key configuration properties in `application.yml`:

### Acquirer Settings
```yaml
acquirer:
  host: localhost          # Acquirer server hostname
  port: 8583              # ISO 8583 port
  timeout: 30000          # Connection timeout (ms)
  max-retries: 3          # Maximum retry attempts
```

### Database Settings
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/payment_gateway
    username: postgres
    password: postgres
```

### Security Settings
```yaml
spring:
  security:
    user:
      name: admin
      password: admin123
```

## Settlement Automation

The system automatically generates daily settlements at 1:00 AM using Spring's scheduled tasks.

```java
@Scheduled(cron = "0 0 1 * * *")
public void generateDailySettlement()
```

To change the schedule, modify the cron expression in `SettlementService.java`.

## Testing

### Run Unit Tests

```bash
mvn test
```

### Test Coverage

The project includes unit tests for:
- Payment service logic
- Card validation and masking
- Settlement generation
- Transaction processing

### Manual Testing

Use the provided Swagger UI at http://localhost:8080/swagger-ui.html to test all APIs interactively.

## Security & PCI Compliance

This implementation follows PCI-DSS best practices:

1. **Card Data Protection**
   - Card numbers are masked (showing only first 6 and last 4 digits)
   - CVV is never stored
   - Sensitive data is hashed when necessary

2. **Audit Logging**
   - All transactions are logged with correlation IDs
   - Failed attempts are tracked
   - Admin actions are audited

3. **Authentication**
   - HTTP Basic Auth (replace with OAuth2/JWT for production)
   - Role-based access control (MERCHANT, ADMIN)

4. **Data Encryption**
   - Use HTTPS in production
   - Enable database encryption at rest
   - Consider tokenization for stored card data

## Monitoring & Logging

### Application Logs

Logs are written to:
- Console (development)
- `logs/payment-gateway.log` (file)

### Actuator Endpoints

Health check and metrics:
```bash
curl http://localhost:8080/actuator/health
curl http://localhost:8080/actuator/metrics
```

## Production Deployment Checklist

- [ ] Change default passwords in `application.yml`
- [ ] Enable HTTPS/TLS
- [ ] Configure proper database credentials
- [ ] Set `spring.jpa.hibernate.ddl-auto=validate`
- [ ] Enable database backups
- [ ] Configure log aggregation (ELK, Splunk)
- [ ] Set up monitoring and alerting
- [ ] Implement rate limiting
- [ ] Enable CSRF protection for web endpoints
- [ ] Use OAuth2/JWT instead of Basic Auth
- [ ] Configure firewall rules
- [ ] Implement PCI-DSS compliance measures
- [ ] Set up disaster recovery procedures

## Architecture Decisions

### Why jPOS?
jPOS is the de facto standard for ISO 8583 processing in Java, offering mature, battle-tested message handling.

### Why PostgreSQL?
Provides ACID compliance, excellent performance, and strong support for financial transactions.

### Why Spring Boot?
Rapid development, extensive ecosystem, production-ready features (actuator, security, etc.).

## Troubleshooting

### Common Issues

**1. Database Connection Failed**
```
Error: Connection refused
Solution: Ensure PostgreSQL is running on port 5432
```

**2. Acquirer Connection Timeout**
```
Error: SocketTimeoutException
Solution: Check acquirer host/port configuration and network connectivity
```

**3. Invalid Card Number**
```
Error: Response code 05
Solution: Use valid test card numbers (e.g., 4111111111111111 for Visa)
```

## Contributing

1. Fork the repository
2. Create a feature branch
3. Make your changes
4. Add tests
5. Submit a pull request

## License

This project is licensed under the Apache License 2.0.

## Support

For issues and questions:
- Create an issue in the repository
- Email: support@paymentgateway.com

## Roadmap

- [ ] Support for additional ISO 8583 message types (refund, batch settlement)
- [ ] Multi-currency support
- [ ] Tokenization service
- [ ] Fraud detection integration
- [ ] 3D Secure support
- [ ] Webhook notifications
- [ ] GraphQL API
- [ ] Performance optimization (caching, connection pooling)
