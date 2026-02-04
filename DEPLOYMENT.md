# Deployment Guide

This guide covers deploying the Payment Gateway in various environments.

## Table of Contents
1. [Local Development](#local-development)
2. [Docker Deployment](#docker-deployment)
3. [Production Deployment](#production-deployment)
4. [Configuration Management](#configuration-management)
5. [Monitoring and Logging](#monitoring-and-logging)

---

## Local Development

### Prerequisites
- Java 21 JDK
- Maven 3.8+
- PostgreSQL 16
- IDE (IntelliJ IDEA, Eclipse, or VS Code)

### Steps

1. **Clone the repository**
```bash
git clone <repository-url>
cd payment-gateway
```

2. **Start PostgreSQL**
```bash
# Using Docker
docker run -d \
  --name payment-gateway-db \
  -e POSTGRES_DB=payment_gateway \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_PASSWORD=postgres \
  -p 5432:5432 \
  postgres:16-alpine

# Or install PostgreSQL locally and create database
createdb payment_gateway
```

3. **Configure application**

Create `src/main/resources/application-dev.yml`:
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/payment_gateway
    username: postgres
    password: postgres

acquirer:
  host: localhost
  port: 8583

logging:
  level:
    com.paymentgateway: DEBUG
```

4. **Build the project**
```bash
mvn clean install
```

5. **Run the application**
```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

6. **Verify deployment**
```bash
curl http://localhost:8080/actuator/health
```

Access Swagger UI at: http://localhost:8080/swagger-ui.html

---

## Docker Deployment

### Using Docker Compose (Recommended for Development/Testing)

1. **Build and start all services**
```bash
docker-compose up -d
```

This will start:
- PostgreSQL database
- Payment Gateway application
- Mock acquirer simulator

2. **Check service status**
```bash
docker-compose ps
```

3. **View logs**
```bash
# All services
docker-compose logs -f

# Specific service
docker-compose logs -f payment-gateway
```

4. **Stop services**
```bash
docker-compose down
```

5. **Clean up (including volumes)**
```bash
docker-compose down -v
```

### Using Docker without Compose

1. **Build the image**
```bash
docker build -t payment-gateway:latest .
```

2. **Run PostgreSQL**
```bash
docker run -d \
  --name payment-gateway-db \
  --network payment-network \
  -e POSTGRES_DB=payment_gateway \
  -e POSTGRES_USER=postgres \
  -e POSTGRES_PASSWORD=postgres \
  postgres:16-alpine
```

3. **Run the application**
```bash
docker run -d \
  --name payment-gateway-app \
  --network payment-network \
  -p 8080:8080 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://payment-gateway-db:5432/payment_gateway \
  -e SPRING_DATASOURCE_USERNAME=postgres \
  -e SPRING_DATASOURCE_PASSWORD=postgres \
  payment-gateway:latest
```

---

## Production Deployment

### Prerequisites
- Kubernetes cluster (or cloud platform)
- Managed PostgreSQL database
- SSL/TLS certificates
- Secrets management system (Vault, AWS Secrets Manager)

### Kubernetes Deployment

1. **Create namespace**
```bash
kubectl create namespace payment-gateway
```

2. **Create secrets**
```bash
kubectl create secret generic db-credentials \
  --from-literal=username=prod_user \
  --from-literal=password=SECURE_PASSWORD \
  -n payment-gateway
```

3. **Deploy PostgreSQL (if not using managed service)**
```yaml
# postgres-deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: postgres
  namespace: payment-gateway
spec:
  replicas: 1
  selector:
    matchLabels:
      app: postgres
  template:
    metadata:
      labels:
        app: postgres
    spec:
      containers:
      - name: postgres
        image: postgres:16-alpine
        env:
        - name: POSTGRES_DB
          value: payment_gateway
        - name: POSTGRES_USER
          valueFrom:
            secretKeyRef:
              name: db-credentials
              key: username
        - name: POSTGRES_PASSWORD
          valueFrom:
            secretKeyRef:
              name: db-credentials
              key: password
        ports:
        - containerPort: 5432
        volumeMounts:
        - name: postgres-storage
          mountPath: /var/lib/postgresql/data
      volumes:
      - name: postgres-storage
        persistentVolumeClaim:
          claimName: postgres-pvc
```

4. **Deploy Payment Gateway**
```yaml
# payment-gateway-deployment.yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: payment-gateway
  namespace: payment-gateway
spec:
  replicas: 3
  selector:
    matchLabels:
      app: payment-gateway
  template:
    metadata:
      labels:
        app: payment-gateway
    spec:
      containers:
      - name: payment-gateway
        image: payment-gateway:1.0.0
        ports:
        - containerPort: 8080
        env:
        - name: SPRING_DATASOURCE_URL
          value: jdbc:postgresql://postgres:5432/payment_gateway
        - name: SPRING_DATASOURCE_USERNAME
          valueFrom:
            secretKeyRef:
              name: db-credentials
              key: username
        - name: SPRING_DATASOURCE_PASSWORD
          valueFrom:
            secretKeyRef:
              name: db-credentials
              key: password
        - name: SPRING_JPA_HIBERNATE_DDL_AUTO
          value: validate
        livenessProbe:
          httpGet:
            path: /actuator/health
            port: 8080
          initialDelaySeconds: 60
          periodSeconds: 10
        readinessProbe:
          httpGet:
            path: /actuator/health
            port: 8080
          initialDelaySeconds: 30
          periodSeconds: 5
        resources:
          requests:
            memory: "512Mi"
            cpu: "500m"
          limits:
            memory: "1Gi"
            cpu: "1000m"
```

5. **Create service and ingress**
```yaml
# payment-gateway-service.yaml
apiVersion: v1
kind: Service
metadata:
  name: payment-gateway
  namespace: payment-gateway
spec:
  selector:
    app: payment-gateway
  ports:
  - port: 80
    targetPort: 8080
  type: LoadBalancer
---
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: payment-gateway-ingress
  namespace: payment-gateway
  annotations:
    cert-manager.io/cluster-issuer: letsencrypt-prod
spec:
  tls:
  - hosts:
    - api.paymentgateway.com
    secretName: payment-gateway-tls
  rules:
  - host: api.paymentgateway.com
    http:
      paths:
      - path: /
        pathType: Prefix
        backend:
          service:
            name: payment-gateway
            port:
              number: 80
```

6. **Apply configurations**
```bash
kubectl apply -f postgres-deployment.yaml
kubectl apply -f payment-gateway-deployment.yaml
kubectl apply -f payment-gateway-service.yaml
```

---

## Configuration Management

### Environment-Specific Configuration

Create separate configuration files:

**application-dev.yml** (Development)
```yaml
spring:
  jpa:
    show-sql: true
    hibernate:
      ddl-auto: update

logging:
  level:
    com.paymentgateway: DEBUG
```

**application-staging.yml** (Staging)
```yaml
spring:
  jpa:
    show-sql: false
    hibernate:
      ddl-auto: validate

logging:
  level:
    com.paymentgateway: INFO
```

**application-prod.yml** (Production)
```yaml
spring:
  jpa:
    show-sql: false
    hibernate:
      ddl-auto: validate

logging:
  level:
    com.paymentgateway: WARN
    
management:
  endpoints:
    web:
      exposure:
        include: health,metrics
```

### Environment Variables

Set via Docker, Kubernetes, or system:
```bash
export SPRING_PROFILES_ACTIVE=prod
export SPRING_DATASOURCE_URL=jdbc:postgresql://prod-db:5432/payment_gateway
export SPRING_DATASOURCE_USERNAME=prod_user
export SPRING_DATASOURCE_PASSWORD=SECURE_PASSWORD
export ACQUIRER_HOST=acquirer.production.com
export ACQUIRER_PORT=8583
```

---

## Monitoring and Logging

### Application Metrics

Access Prometheus-compatible metrics:
```bash
curl http://localhost:8080/actuator/metrics
```

### Health Checks

```bash
curl http://localhost:8080/actuator/health
```

### Centralized Logging

**ELK Stack Integration:**

1. Add Logstash dependency to pom.xml
2. Configure logback-spring.xml:
```xml
<appender name="LOGSTASH" class="net.logstash.logback.appender.LogstashTcpSocketAppender">
    <destination>logstash-server:5000</destination>
    <encoder class="net.logstash.logback.encoder.LogstashEncoder"/>
</appender>
```

### Alerting

Set up alerts for:
- High error rates
- Transaction failures
- Database connection issues
- High response times
- Settlement job failures

Example Prometheus alert rules:
```yaml
groups:
- name: payment_gateway
  rules:
  - alert: HighErrorRate
    expr: rate(http_server_requests_seconds_count{status="5xx"}[5m]) > 0.05
    for: 5m
    annotations:
      summary: "High error rate detected"
```

---

## Database Migrations

For production, use Flyway:

1. **Add Flyway dependency**
```xml
<dependency>
    <groupId>org.flywaydb</groupId>
    <artifactId>flyway-core</artifactId>
</dependency>
```

2. **Create migration scripts** in `src/main/resources/db/migration/`:
```sql
-- V1__initial_schema.sql
CREATE TABLE transactions (
    id BIGSERIAL PRIMARY KEY,
    correlation_id VARCHAR(50) UNIQUE NOT NULL,
    ...
);
```

3. **Configure Flyway**
```yaml
spring:
  flyway:
    enabled: true
    locations: classpath:db/migration
```

---

## Backup and Recovery

### Database Backup

**Automated daily backups:**
```bash
#!/bin/bash
# backup.sh
DATE=$(date +%Y%m%d_%H%M%S)
pg_dump -h localhost -U postgres payment_gateway > backup_$DATE.sql
```

**Restore from backup:**
```bash
psql -h localhost -U postgres payment_gateway < backup_20250204_120000.sql
```

### Disaster Recovery

1. Regular backups (daily)
2. Replication setup (master-slave)
3. Point-in-time recovery capability
4. Documented recovery procedures
5. Regular disaster recovery drills

---

## Security Hardening

### Production Checklist

- [ ] Change all default passwords
- [ ] Enable HTTPS/TLS
- [ ] Implement OAuth2/JWT authentication
- [ ] Enable CSRF protection
- [ ] Configure firewall rules
- [ ] Enable database encryption at rest
- [ ] Use secrets management (Vault, AWS Secrets Manager)
- [ ] Implement rate limiting
- [ ] Enable security headers
- [ ] Regular security audits
- [ ] Keep dependencies updated
- [ ] Implement intrusion detection
- [ ] Enable audit logging
- [ ] Configure secure session management

---

## Performance Tuning

### Database Optimization

```sql
-- Create indexes
CREATE INDEX idx_transactions_date ON transactions(created_at);
CREATE INDEX idx_transactions_merchant ON transactions(merchant_id);

-- Analyze query performance
EXPLAIN ANALYZE SELECT * FROM transactions WHERE created_at > NOW() - INTERVAL '1 day';
```

### JVM Tuning

```bash
java -Xms1g -Xmx2g \
     -XX:+UseG1GC \
     -XX:MaxGCPauseMillis=200 \
     -XX:+HeapDumpOnOutOfMemoryError \
     -jar payment-gateway.jar
```

### Connection Pool Configuration

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 20
      minimum-idle: 5
      connection-timeout: 30000
      idle-timeout: 600000
```

---

## Troubleshooting

### Common Issues

**1. Application won't start**
- Check database connectivity
- Verify Java version (must be 21+)
- Check port 8080 availability
- Review application logs

**2. High CPU usage**
- Check for database query issues
- Review connection pool settings
- Monitor garbage collection

**3. Memory leaks**
- Enable heap dumps
- Use profiling tools (VisualVM, JProfiler)
- Review connection management

---

## Support and Maintenance

### Regular Maintenance Tasks

**Daily:**
- Monitor error rates
- Check settlement generation
- Review transaction volumes

**Weekly:**
- Review audit logs
- Check database performance
- Update dependencies

**Monthly:**
- Security patch updates
- Performance analysis
- Capacity planning review

---

## Rollback Procedures

### Application Rollback

**Kubernetes:**
```bash
kubectl rollout undo deployment/payment-gateway -n payment-gateway
```

**Docker:**
```bash
docker-compose down
docker-compose pull payment-gateway:previous-version
docker-compose up -d
```

### Database Rollback

Always test migrations on staging first. Keep rollback scripts ready:
```sql
-- V1_rollback.sql
DROP TABLE IF EXISTS new_table;
ALTER TABLE transactions DROP COLUMN new_column;
```

---

## Conclusion

This deployment guide covers the essential aspects of deploying the Payment Gateway. Always follow your organization's specific deployment policies and security requirements. For production deployments, conduct thorough testing in staging environments first.
