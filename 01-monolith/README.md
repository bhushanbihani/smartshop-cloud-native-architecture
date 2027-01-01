# SmartShop — 01 Monolith
First milestone of the Cloud-Native Solution Architect bootcamp. One Java process, one local MySQL database, three business modules. Java 21 / Spring Boot 3.5.8 / Maven / MySQL 8 / Spring Data JPA / OpenAPI / Actuator.

## Architecture
```mermaid
flowchart TD
    C[Customer or Swagger UI] --> O[Order Controller]
    subgraph JVM[One Spring Boot JVM]
      O --> S[Order Service - Transaction boundary]
      S --> I[Inventory Service - reserve stock]
      S --> P[Payment Service - simulate charge]
      S --> R[Order Repository]
      I --> IR[Product Repository]
      P --> PR[Payment Repository]
    end
    R --> D[(MySQL smartshop_db)]
    IR --> D
    PR --> D
```
The modules call each other using Java methods (not HTTP). The order service owns the transaction. All database changes commit together or roll back together. Inventory uses a pessimistic write lock to avoid simultaneous stock decrements. Payments are simulated: there is no external payment gateway.

## 1. Extract and import (Windows / Eclipse)
Extract the ZIP into the cloned repository root (not inside a second 01-monolith folder). The resulting path should be `smartshop-cloud-native-architecture/01-monolith/pom.xml`.
In Eclipse: File > Import > Maven > Existing Maven Projects > Browse to 01-monolith > select pom.xml > Finish. Use Java 21. Wait for Maven dependency download, then inspect the Problems tab.

## 2. Database setup (next checkpoint)
Using your local administrator account, run sql/01-create-database.sql in MySQL Workbench or MySQL CLI. This creates a dedicated database and least-scope local lab user. Keep the generated password private. If the user already exists, use its existing password; IF NOT EXISTS does not reset it. Hibernate generates the tables at startup. This is a learning configuration, not a production migration strategy.
From Windows CMD in the extracted 01-monolith folder, run:
```cmd
set "DB_USERNAME=smartshop_app"
set "DB_PASSWORD=YOUR_PRIVATE_PASSWORD"
mvn clean test
mvn spring-boot:run
```
Replace YOUR_PRIVATE_PASSWORD locally; never post it in chat or commit it. Environment variables are scoped to this CMD process and its children. For Eclipse Run Configurations > Java Application > Environment, add the same variables; keep the launch configuration local. CMD values containing special characters may need shell-specific escaping; use Eclipse's Environment tab instead if necessary. Optional DB_URL defaults to jdbc:mysql://localhost:3306/smartshop_db. Optional SERVER_PORT defaults to 8080. Close CMD to discard variables.

## 3. Verify runtime
- http://localhost:8080/actuator/health (expected UP)
- http://localhost:8080/swagger-ui/index.html
- http://localhost:8080/v3/api-docs

| Method | Endpoint | Result |
|---|---|---|
| GET | /api/products | Seed products and stock |
| POST | /api/orders | 201 confirmed, or controlled error |
| GET | /api/orders | Order history |
| GET | /api/orders/{id} | Order status |
| GET | /api/payments/order/{orderId} | Recorded payment |

Success example (Swagger request body):
```json
{"customer":"Demo Customer","sku":"MOBILE01","quantity":2,"paymentOutcome":"SUCCESS"}
```
Expected: HTTP 201, CONFIRMED, total 30000.00, mobile stock decreases by 2. Initial stock is 12 on a fresh database.

Failure example: same body with paymentOutcome FAIL. Expected HTTP 422 PAYMENT_DECLINED, order/payment counts and inventory remain unchanged from immediately before failure. An ID sequence gap is normal. A declined payment record is deliberately rolled back in this version. Real external charges are not reversible by a database transaction; distributed compensation and durable audit are future labs. Requests do not yet implement idempotency; repeated successful requests create separate orders.

Try quantity 0 (HTTP 400), unknown SKU (404), or quantity greater than stock (409). Sample data is seeded only for missing SKUs, so restarting won't reset inventory.

## 4. Build and test
```cmd
mvn clean verify
```
JUnit 5 integration tests run with a dedicated in-memory H2 database in MySQL compatibility mode, no local MySQL/password required. This is not a substitute for runtime testing against MySQL. Runnable JAR is target/smartshop-monolith-1.0.0.jar (database environment variables required).
```cmd
java -jar target\smartshop-monolith-1.0.0.jar
```
## 5. Git checkpoint (only after testing)
From repository root use git status and git diff --stat to review, then git add 01-monolith, git commit -m "Add SmartShop monolith lab", and git push. Never include secrets, target or local IDE metadata. This package does not modify the remote repository.

## Lab limitations
Localhost-only binding; no authentication/authorization, HTTPS, production secret manager, distributed payment, schema migrations, pagination, or cloud resources. Keep it local. These are intentional learning simplifications. Later versions extract services, add Docker, Kafka, resilience, Kubernetes and AWS, then Spring AI. All amounts are INR.
