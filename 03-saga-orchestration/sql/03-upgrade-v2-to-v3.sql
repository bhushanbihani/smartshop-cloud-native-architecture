-- Stop all V2/V3 services and back up the three databases before running.
-- Run as MySQL administrator, against existing V2 schema only.
-- DDL auto-commits in MySQL. Each addition is guarded for safe re-execution.
USE smartshop_inventory_db;
SET @ddl = IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='reservations' AND column_name='released'),
  'SELECT "released already exists" AS migration_info',
  'ALTER TABLE reservations ADD COLUMN released BOOLEAN NOT NULL DEFAULT FALSE');
PREPARE migration_stmt FROM @ddl;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;
SET @ddl = IF(
  EXISTS(SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='reservations' AND column_name='released_at'),
  'SELECT "released_at already exists" AS migration_info',
  'ALTER TABLE reservations ADD COLUMN released_at DATETIME(6) NULL');
PREPARE migration_stmt FROM @ddl;
EXECUTE migration_stmt;
DEALLOCATE PREPARE migration_stmt;
-- V2 Hibernate may use native ENUM. Widen to VARCHAR to accept new Saga states.
ALTER TABLE smartshop_order_db.orders MODIFY COLUMN status VARCHAR(40) NOT NULL;
-- Existing reservations are not automatically released. V2 rows default to released=false.
-- No payment schema change.
SHOW COLUMNS FROM smartshop_inventory_db.reservations;
SHOW COLUMNS FROM smartshop_order_db.orders LIKE 'status';
