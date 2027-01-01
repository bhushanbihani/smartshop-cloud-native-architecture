-- Run after the application first starts. Read-only verification.
USE smartshop_db;
SELECT sku, name, price, stock FROM products ORDER BY sku;
SELECT id, customer, sku, quantity, total, status, created_at FROM orders ORDER BY id DESC;
SELECT id, order_id, amount, status, created_at FROM payments ORDER BY id DESC;
