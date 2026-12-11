CREATE DATABASE IF NOT EXISTS javapay
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_0900_ai_ci;

USE javapay;

CREATE TABLE IF NOT EXISTS customers (
    id CHAR(36) NOT NULL PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    phone VARCHAR(25) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_customers_name CHECK (CHAR_LENGTH(TRIM(full_name)) >= 2)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS accounts (
    id CHAR(36) NOT NULL PRIMARY KEY,
    account_number VARCHAR(20) NOT NULL UNIQUE,
    customer_id CHAR(36) NOT NULL,
    type ENUM('SAVINGS', 'FIXED_TERM') NOT NULL,
    balance DECIMAL(19,0) NOT NULL DEFAULT 0,
    status ENUM('ACTIVE', 'FROZEN', 'CLOSED') NOT NULL DEFAULT 'ACTIVE',
    opened_at DATE NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_accounts_customer FOREIGN KEY (customer_id)
        REFERENCES customers(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_accounts_balance CHECK (balance >= 0),
    INDEX idx_accounts_customer (customer_id),
    INDEX idx_accounts_status (status),
    INDEX idx_accounts_type (type)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS savings_account_details (
    account_id CHAR(36) NOT NULL PRIMARY KEY,
    annual_interest_rate DECIMAL(6,3) NOT NULL,
    minimum_interest_balance DECIMAL(19,0) NOT NULL DEFAULT 0,
    CONSTRAINT fk_savings_account FOREIGN KEY (account_id)
        REFERENCES accounts(id) ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT chk_savings_rate CHECK (annual_interest_rate >= 0 AND annual_interest_rate <= 100),
    CONSTRAINT chk_savings_minimum CHECK (minimum_interest_balance >= 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS term_deposit_details (
    account_id CHAR(36) NOT NULL PRIMARY KEY,
    annual_interest_rate DECIMAL(6,3) NOT NULL,
    term_months INT NOT NULL,
    maturity_date DATE NOT NULL,
    CONSTRAINT fk_term_account FOREIGN KEY (account_id)
        REFERENCES accounts(id) ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT chk_term_rate CHECK (annual_interest_rate >= 0 AND annual_interest_rate <= 100),
    CONSTRAINT chk_term_months CHECK (term_months BETWEEN 1 AND 120)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS bank_transactions (
    id CHAR(36) NOT NULL PRIMARY KEY,
    account_id CHAR(36) NOT NULL,
    type ENUM('DEPOSIT', 'WITHDRAWAL', 'INTEREST_CREDIT') NOT NULL,
    amount DECIMAL(19,0) NOT NULL,
    description VARCHAR(200) NOT NULL,
    occurred_at DATETIME NOT NULL,
    CONSTRAINT fk_transactions_account FOREIGN KEY (account_id)
        REFERENCES accounts(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    CONSTRAINT chk_transactions_amount CHECK (amount > 0),
    INDEX idx_transactions_account_date (account_id, occurred_at),
    INDEX idx_transactions_account_type_date (account_id, type, occurred_at)
) ENGINE=InnoDB;

CREATE USER IF NOT EXISTS 'javapay_app'@'localhost' IDENTIFIED BY 'change-this-password';
GRANT SELECT, INSERT, UPDATE, DELETE ON javapay.* TO 'javapay_app'@'localhost';
FLUSH PRIVILEGES;