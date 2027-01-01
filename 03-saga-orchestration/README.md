# SmartShop V3 — REST Saga Orchestration

Java 21 · Spring Boot 3.5.8 · Maven · MySQL 8 · Swagger · Actuator. Three independently deployable services. No Docker/Kafka yet. V1 and V2 remain unchanged in their own folders. V3 reuses the three V2 MySQL databases, credentials, ports and Java package names; the Maven artifact IDs are distinct (smartshop-saga-order-service, smartshop-saga-inventory-service, smartshop-saga-payment-service) for Eclipse import.

## 1. Extract and import (current checkpoint)
Extract the ZIP into the Git repository root, alongside 01-monolith and 02-microservices. Eclipse: File > Import > Maven > Existing Maven Projects > Browse to 03-saga-orchestration > choose three service POMs (root aggregator optional) > Finish. Check Problems. If Eclipse reports a project-name conflict, use Advanced name templates or import the V3 project into a separate workspace; never overwrite/delete the V2 source. Import only; do not run until next checkpoint.

## 2. Schema upgrade (later checkpoint)
This lab deliberately reuses V2 data to recover an existing failed order. Do not run V2 and V3 services simultaneously: same ports and same databases; after migration old V2 code must not write to the upgraded databases.

1. Stop all three V2 services. Back up the three existing databases first. On Windows CMD, use a private path, not Git:
   
   ```cmd
   mysqldump -h localhost -P 3306 -u root -p --single-transaction --databases smartshop_order_db smartshop_inventory_db smartshop_payment_db --result-file="%USERPROFILE%\smartshop-v2-backup.sql"
   ```

   Verify the dump succeeded and the file is nonempty. Keep backups offline/private. Do not restore blindly.
2. In local MySQL administrator session run sql/03-upgrade-v2-to-v3.sql. It adds released (default false) and released_at (nullable) to Inventory reservations, and converts Order status to VARCHAR(40) for the Saga states. Existing rows stay intact. V2 MySQL may have used ENUM, so the explicit change is important. The guarded column creation and repeatable status widening allow retry after partial migration. MySQL DDL auto-commits; this is not an all-or-nothing migration. No payment change. If schema differs from the V2 lab, stop and inspect first.
3. On a **fresh** database only (no V2 data), use sql/01-create-service-databases.sql and let Hibernate initialize tables on first startup; do not execute the V2-upgrade script against absent tables. Do not recreate users for existing V2.
4. V3 uses Hibernate update for this lab; production should use reviewed migrations with a separate database admin identity. Do not downgrade against upgraded data. To run V2 later, use a separate copy restored from the pre-upgrade backup and distinct ports.

## 3. Build and run (later checkpoint)
From 03-saga-orchestration, `mvn clean package -DskipTests`. Three projects may also build independently.
Create new Eclipse Java Application run configs (not V2 configs). Reuse existing private database usernames/passwords and same URLs, never commit shared .launch.

| Service | Main class | Port | Environment vars |
|---|---|---:|---|
| Inventory | com.smartshop.inventory.InventoryApplication | 8082 | INVENTORY_DB_USERNAME, INVENTORY_DB_PASSWORD, INVENTORY_DB_URL |
| Payment | com.smartshop.payment.PaymentApplication | 8083 | PAYMENT_DB_USERNAME, PAYMENT_DB_PASSWORD, PAYMENT_DB_URL |
| Order | com.smartshop.order.OrderApplication | 8081 | ORDER_DB_USERNAME, ORDER_DB_PASSWORD, ORDER_DB_URL, INVENTORY_BASE_URL, PAYMENT_BASE_URL |

Database URL defaults: jdbc:mysql://localhost:3306/smartshop_inventory_db, jdbc:mysql://localhost:3306/smartshop_payment_db, jdbc:mysql://localhost:3306/smartshop_order_db. Existing DB user names smartshop_inventory_app, smartshop_payment_app, smartshop_order_app. Downstream URLs http://localhost:8082 and http://localhost:8083. Start Inventory, Payment, Order. Each must report UP on /actuator/health. Swagger /swagger-ui/index.html on each port. All services localhost-only.
Inventory optional env FAIL_RELEASE=true simulates a release-only fault before modifying database. Default false. Restart Inventory to change it; no need to stop other services for that experiment.

## 4. Architecture and invariants
```mermaid
sequenceDiagram
  participant O as Order (orchestrator)
  participant I as Inventory
  participant P as Payment
  O->>I: POST /api/reservations
  I-->>O: reserved; local DB commit
  O->>P: POST /api/payments
  P-->>O: DECLINED; local DB commit
  O->>P: GET /api/payments/order/{id}
  P-->>O: matching durable DECLINED
  O->>I: POST /api/reservations/{id}/release
  I-->>O: released=true; local DB commit
  O->>O: persist CANCELLED
```

- Order owns orchestration and uses separate repository commits; no shared transaction across services.
- Payment final outcome for an order is immutable under the lab API. Orchestrator checks durable DECLINED with matching ID and amount before every actual compensation attempt. No refund needed for a declined simulated charge.
- Inventory holds product then reservation write locks, in the same lock order for reserve and release. Restores quantity and marks reservation released in one local transaction. Replays return released=true without incrementing stock again. A released reservation cannot be reused to reserve stock again. Mismatched SKU or quantity is rejected. Records are retained for audit.
- Order uses conditional local updates for compensation state transitions. A late failure cannot downgrade CANCELLED. If release commits but reply is lost, a later recovery repeats release safely. If Order crashes after release but before recording CANCELLED, explicit recovery reconciles the retained marker.
- Recovery endpoint never trusts a caller-supplied payment outcome or amount. For a missing/unreachable payment or invalid response, it does not release inventory (202 with stored order state if remote call fails; manual recovery returns 409 on a nonmatching/nondeclined response). Payment APPROVED or unknown is not automatically compensated. For PAYMENT_UNKNOWN recovery works only after a matching durable decline is found. A stored APPROVED outcome requires reconciliation outside this compensation lab.
- CANCELLED is terminal for this workflow. For recovery, a CANCELLED order returns 200 without calling remote services. For a new decline that successfully compensates, POST order returns 422 with CANCELLED (business failure, compensation success).
- Status COMPENSATION_PENDING means release attempt started; COMPENSATION_FAILED means payment decline verification or release could not be confirmed, including an ambiguous response. Neither proves stock remains reserved. Retry the Order recovery endpoint, never blindly increment inventory or create another order.
- This is local teaching code, not production security. Inventory release endpoint is internal by convention and must not be called directly by customers; there is no service authentication or authorization yet. A caller that can access the internal endpoint could bypass the orchestrator. Never expose it beyond localhost. Do not manually modify records.
- No background recovery, multi-instance workflow lease, full end-to-end order creation idempotency, distributed tracing, circuit breaker, real payment, or automatic reconciliation for PENDING, STOCK_RESERVED, INVENTORY_UNKNOWN states. A crash can leave them awaiting operator reconciliation; not safe to blindly retry. Only matching confirmed declines are eligible for compensation. A concurrent conflicting operation can fail on locks/unique constraints; use the recovery API, not raw SQL. No automatic application-level retries.

## 5. Practical failure tests (execute only after upgrade + healthy startup)

### A. Recover the existing V2 decline
From Order Swagger (8081), find the PAYMENT_DECLINED_STOCK_RESERVED UUID in GET /api/orders. Execute POST /api/orders/{id}/recover with that UUID. No request body.
Expected 200, status CANCELLED. In the actual V2 baseline (one approved, one declined, stock 10), stock becomes 11, two orders and two payment records remain, declined reservation now released=true; approved reservation remains released=false. Run sql/02-inspect-state.sql read-only.
Repeat recovery for the same ID twice: HTTP 200, stock remains 11. To specifically exercise Inventory idempotency (only on that already released declined reservation), use Inventory Swagger POST /api/reservations/{id}/release with {"sku":"MOBILE01","quantity":1}; repeat twice, stock remains 11. Never call direct release on an approved or unknown reservation.

### B. New decline with auto-compensation
Order POST /api/orders:
```json
{"customer":"Bhushan","sku":"MOBILE01","quantity":1,"paymentOutcome":"FAIL"}
```
Expect HTTP 422 CANCELLED, new declined payment, reservation released=true, stock unchanged from immediately before the request. No real charge.

### C. Confirmed success regression
Same request with SUCCESS. Expect HTTP 201 CONFIRMED, new payment APPROVED, new reservation released=false, stock decreases by one. Attempt POST /api/orders/{confirmed-id}/recover: expect HTTP 409 ORDER_NOT_RECOVERABLE, stock unchanged.

### D. Compensation failure and recovery
Restart only Inventory with FAIL_RELEASE=true. Confirm its health UP. Submit one new order with FAIL. Reservation succeeds; simulated payment is declined; release receives HTTP 503. Expect Order HTTP 202 COMPENSATION_FAILED, stock decreases by one, reservation released=false, payment DECLINED. Repeated recovery while fault is on should remain failed without stock increase. Restart Inventory with FAIL_RELEASE=false (or remove env var); health UP. Recover failed ID via Order POST /api/orders/{id}/recover. Expect 200 CANCELLED and stock restored once. Repeat; stock unchanged.

### E. Unknown payment outcome
Stop Payment, leave Inventory and Order running. Create one new order (SUCCESS or FAIL). Expect HTTP 202 PAYMENT_UNKNOWN; stock is reserved. Recovery while Payment unavailable returns 202 without release. Restart Payment; if no stored payment exists, recovery still returns 202 with no release. This represents ambiguous outcome; do not manufacture a decline or manually change stock to make test pass. A confirmed approved payment is not a decline. This lab intentionally has no automatic reconciliation for missing payment rows. Use fresh test order IDs; preserve evidence.

### F. Verification endpoints
GET Order /api/orders/{id}, GET Inventory /api/reservations/{id}, GET Payment /api/payments/order/{id}. Verify both business status and stock. Health UP checks local service/database only, not whole Saga.

## 6. Git
After tests, review and commit only 03-saga-orchestration. Never commit credentials, private database dumps, generated target or local Eclipse configuration. This ZIP does not modify your repository remotely.
