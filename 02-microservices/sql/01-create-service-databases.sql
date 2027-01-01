-- Run as local MySQL admin. Save generated passwords privately. Existing users keep their existing passwords.

-- Inventory: independent database and restricted local user.
CREATE DATABASE IF NOT EXISTS smartshop_inventory_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS 'smartshop_inventory_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
ON smartshop_inventory_db.* TO 'smartshop_inventory_app'@'localhost';

-- Payment: independent database and restricted local user.
CREATE DATABASE IF NOT EXISTS smartshop_payment_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS 'smartshop_payment_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
ON smartshop_payment_db.* TO 'smartshop_payment_app'@'localhost';

-- Order: independent database and restricted local user.
CREATE DATABASE IF NOT EXISTS smartshop_order_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS 'smartshop_order_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
ON smartshop_order_db.* TO 'smartshop_order_app'@'localhost';
