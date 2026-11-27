CREATE DATABASE IF NOT EXISTS online_wallet CHARACTER SET utf8mb4;
USE online_wallet;

CREATE TABLE IF NOT EXISTS users (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  name VARCHAR(100) NOT NULL,
  email VARCHAR(150) NOT NULL UNIQUE,
  password_hash VARCHAR(255) NOT NULL,
  role ENUM('CUSTOMER','ADMIN') NOT NULL DEFAULT 'CUSTOMER',
  status ENUM('ACTIVE','BLOCKED') NOT NULL DEFAULT 'ACTIVE',
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS accounts (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  user_id BIGINT NOT NULL UNIQUE,
  account_number CHAR(16) CHARACTER SET ascii NOT NULL UNIQUE,
  balance DECIMAL(15,2) NOT NULL CHECK (balance >= 0),
  currency CHAR(3) NOT NULL DEFAULT 'INR',
  FOREIGN KEY (user_id) REFERENCES users(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS beneficiaries (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  owner_id BIGINT NOT NULL,
  account_id BIGINT NOT NULL,
  nickname VARCHAR(100) NOT NULL,
  UNIQUE (owner_id, account_id),
  FOREIGN KEY (owner_id) REFERENCES users(id),
  FOREIGN KEY (account_id) REFERENCES accounts(id)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS transactions (
  id BIGINT PRIMARY KEY AUTO_INCREMENT,
  from_account_id BIGINT,
  to_account_id BIGINT NOT NULL,
  amount DECIMAL(15,2) NOT NULL CHECK (amount > 0),
  kind ENUM('DEMO_CREDIT','TRANSFER') NOT NULL,
  status ENUM('COMPLETED','FAILED') NOT NULL,
  reference_code CHAR(36) CHARACTER SET ascii NOT NULL UNIQUE,
  note VARCHAR(150) NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  FOREIGN KEY (from_account_id) REFERENCES accounts(id),
  FOREIGN KEY (to_account_id) REFERENCES accounts(id)
) ENGINE=InnoDB;

-- Serialize account status, beneficiary changes and transfers for this classroom app.
CREATE TABLE IF NOT EXISTS wallet_write_lock (id INT PRIMARY KEY) ENGINE=InnoDB;
INSERT IGNORE INTO wallet_write_lock (id) VALUES (1);
