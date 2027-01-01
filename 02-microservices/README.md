# SmartShop V2 — synchronous REST microservices

This is the next independent architecture checkpoint. Keep 01-monolith unchanged. Three Spring Boot 3.5.8 services (Java 21, Maven, MySQL 8, Spring Data JPA, Swagger/OpenAPI, Actuator); no Kafka, Docker, gateway, service discovery or Kubernetes yet. Each project builds and runs independently. The root POM merely aggregates builds.

## 1. Extract / Eclipse import
Extract ZIP into the cloned Git repository root. Expect 02-microservices/pom.xml plus three service folders. Do not overwrite 01-monolith. Eclipse: File > Import > Maven > Existing Maven Projects, browse to 02-microservices, select the three service POMs (root aggregator optional), Finish. Wait for imports and check Problems. Java 21. Do not run until database setup.

## Architecture
```mermaid
flowchart TD
    C[Swagger or Customer] --> O[Order service :8081]
    O -->|REST POST reservations| I[Inventory service :8082]
    O -->|REST POST payments| P[Payment service :8083]
    O --> OD[(smartshop_order_db)]
    I --> ID[(smartshop_inventory_db)]
    P --> PD[(smartshop_payment_db)]
```
Each service owns its data and local commits. All three databases use the existing local MySQL instance for this lab; this is logical ownership, not separate physical database servers. There are no shared Java service dependencies and no cross-database joins in application code. Inventory and Payment APIs are internal in concept, but exposed locally for learning.

## 2. Database setup (after import checkpoint)
Run sql/01-create-service-databases.sql in local MySQL admin session. It creates three dedicated databases and accounts; generated passwords must be saved privately. Existing users are not reset by IF NOT EXISTS; use their current passwords or reset deliberately. The existing V1 database and account are not touched. Hibernate creates tables on first startup. Each user is granted access to only its own database; DDL privileges are for the lab only.
Use Eclipse Run Configurations > Java Application > Environment. Configure privately; avoid saving shared launch files. Each service has default local JDBC URL and port. Set the following:

| Service | Main class | Username env var / value | Password env var | Optional URL env var |
|---|---|---|---|---|
| Inventory | com.smartshop.inventory.InventoryApplication | INVENTORY_DB_USERNAME / smartshop_inventory_app | INVENTORY_DB_PASSWORD | INVENTORY_DB_URL |
| Payment | com.smartshop.payment.PaymentApplication | PAYMENT_DB_USERNAME / smartshop_payment_app | PAYMENT_DB_PASSWORD | PAYMENT_DB_URL |
| Order | com.smartshop.order.OrderApplication | ORDER_DB_USERNAME / smartshop_order_app | ORDER_DB_PASSWORD | ORDER_DB_URL |

Default URLs: jdbc:mysql://localhost:3306/smartshop_inventory_db, smartshop_payment_db, smartshop_order_db respectively (each with same JDBC prefix). Optional ORDER service overrides INVENTORY_BASE_URL and PAYMENT_BASE_URL default to http://localhost:8082 and http://localhost:8083. SERVER_PORT is optional per process. Services bind to 127.0.0.1.

## 3. Build / run (later)
From 02-microservices, `mvn clean package -DskipTests` compiles all modules. No automated tests added in V2 at learner request; build does not verify runtime. Run Inventory, then Payment, then Order, in three Eclipse Java Application launch configurations. Or use `mvn spring-boot:run` in each service directory with its own variables set.
Check each local health endpoint; Order's default health covers its own DB, not downstream service readiness.

| Service | Health | Swagger |
|---|---|---|
| Inventory | http://localhost:8082/actuator/health | http://localhost:8082/swagger-ui/index.html |
| Payment | http://localhost:8083/actuator/health | http://localhost:8083/swagger-ui/index.html |
| Order | http://localhost:8081/actuator/health | http://localhost:8081/swagger-ui/index.html |

## 4. Practical API lab (later)
Inventory startup seeds Smartphone MOBILE01 (12 stock), Laptop LAPTOP01 (5), Wireless Headset HEADSET01 (20) on a fresh DB. GET /api/products on Inventory lists them. Order POST /api/orders uses the same request shape as V1:
```json
{"customer":"Bhushan","sku":"MOBILE01","quantity":1,"paymentOutcome":"SUCCESS"}
```
Expect HTTP 201, CONFIRMED, total 15000.00, UUID order ID. Order GET /api/orders/{id} returns durable status. Inventory GET /api/reservations/{orderId} and Payment GET /api/payments/order/{orderId} inspect downstream records. Do not post to those internal APIs manually during normal tests. Check SQL using sql/02-inspect-state.sql.

| Experiment | Expected HTTP from Order | Order status | Downstream state |
|---|---|---|---|
| Success | 201 | CONFIRMED | Inventory decrement/reservation + approved payment |
| Known insufficient stock / unknown SKU | 409 | INVENTORY_REJECTED | No new reservation or payment |
| Simulated payment FAIL | 422 | PAYMENT_DECLINED_STOCK_RESERVED | Stock stays reserved; declined payment record committed |
| Stop Payment service then order | 202 | PAYMENT_UNKNOWN | Stock stays reserved; payment may or may not have been processed in general |
| Stop Inventory service then order | 202 | INVENTORY_UNKNOWN | Payment not attempted; inventory outcome may be unknown |

Explicitly compare with V1: after a successful order from fresh V2 stock 11, then a declined order stock 10, two order rows, two payment rows (one DECLINED), two reservations. No automatic compensation yet. These values assume exactly one success and one decline. V1 has its own independent data. A connection timeout does not prove a remote commit failed. 202 means accepted but not confirmed; this baseline has no worker to resolve unknown states automatically. Inspect by order ID before any manual intervention. Do not simply repeat POST: new orders get new UUIDs. Existing sequential same-ID downstream calls return the existing matching record, but concurrent conflicting calls may fail on unique constraints. This is not an end-to-end idempotency guarantee.

## 5. Architecture lessons / intentional limitations
- Inventory transaction reserves stock and records reservation in its own database. Payment commits its own approved or declined simulated record. Order persists progress through separate repository transactions; no transaction spans the services.
- Order uses REST with 2-second connect timeout and 4-second read timeout. No automatic application retries. Response errors and ambiguous outcomes are surfaced with durable status where the Order DB is available. If Order itself crashes or its database fails during status persistence, records may remain PENDING or STOCK_RESERVED. No restart recovery yet.
- Reservation is not automatically released on decline; deliberate partial success demonstration before Saga/compensation. Real payment providers not used.
- No authentication/authorization, TLS, production migrations, bulkheads, circuit breaker, health dependency checks, reconciliation worker, pagination, idempotency key API or distributed tracing. Localhost-only. Defaults and simulated outcomes for learning only.
- Future checkpoint: implement safe compensation / recovery, then containerization, Kafka, Kubernetes, AWS, Spring AI.

## 6. Git
After local verification, stage only 02-microservices, review staged files, commit and push yourself. Never commit database passwords, local launch files or target artifacts. V1 remains unchanged; this ZIP does not modify the remote.
