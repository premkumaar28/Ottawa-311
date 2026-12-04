-- Ottawa 311 Infrastructure Reporting System - MySQL DDL
-- Safe to run more than once: nothing is dropped and existing rows are kept.
-- The web app also runs this file automatically at startup if the tables are missing.

CREATE DATABASE IF NOT EXISTS ottawa311_db;
USE ottawa311_db;

-- 1. Users (PR0001 + account verification & recovery)
CREATE TABLE IF NOT EXISTS users (
    user_id INT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL, -- RESIDENT, WORKER or SUPERVISOR
    department VARCHAR(50) NOT NULL DEFAULT '',
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    verification_token VARCHAR(100) DEFAULT NULL,
    reset_token VARCHAR(100) DEFAULT NULL,
    reset_expires_at TIMESTAMP NULL DEFAULT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 2. Reports (PR0002 - PR0012)
CREATE TABLE IF NOT EXISTS reports (
    report_id VARCHAR(30) PRIMARY KEY,
    owner_email VARCHAR(254) NOT NULL,
    location VARCHAR(200) NOT NULL,
    category VARCHAR(50) NOT NULL,
    description TEXT NOT NULL,
    urgency VARCHAR(20) NOT NULL,
    photo_name VARCHAR(100) NOT NULL DEFAULT '',
    department VARCHAR(50) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED',
    notes VARCHAR(500) NOT NULL DEFAULT '',
    submitted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    closed_at TIMESTAMP NULL DEFAULT NULL,
    FOREIGN KEY (owner_email) REFERENCES users(email) ON DELETE CASCADE
);

-- 3. Demo accounts (generate PBKDF2 hashes with PasswordHasher.main before executing)
INSERT IGNORE INTO users (email, password_hash, role, department, email_verified) VALUES
('resident@example.test', '<HASH_FOR_resident123>', 'RESIDENT', '', TRUE),
('worker@example.test', '<HASH_FOR_worker123>', 'WORKER', 'Roads', TRUE),
('sidewalkworker@example.test', '<HASH_FOR_worker123>', 'WORKER', 'Sidewalks', TRUE),
('supervisor@example.test', '<HASH_FOR_supervisor123>', 'SUPERVISOR', '', TRUE);
