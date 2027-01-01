-- Run once in your local MySQL admin session.
-- Dedicated sandbox database; does not touch any other database.
CREATE DATABASE IF NOT EXISTS smartshop_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
-- MySQL generates a random password. Copy the returned password privately.
-- Run only if this user does not already exist; otherwise retain the existing account.
CREATE USER IF NOT EXISTS 'smartshop_app'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
-- Local lab only: Hibernate creates/updates tables.
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES
ON smartshop_db.* TO 'smartshop_app'@'localhost';
