USE javapay;

INSERT INTO customers (id, full_name, email, phone) VALUES
('10000000-0000-4000-8000-000000000001', 'Camila Ejemplo', 'camila.ejemplo@example.test', '+56 9 1111 1111'),
('10000000-0000-4000-8000-000000000002', 'Diego Demostración', 'diego.demo@example.test', '+56 9 2222 2222')
ON DUPLICATE KEY UPDATE full_name = VALUES(full_name);

INSERT INTO accounts (id, account_number, customer_id, type, balance, status, opened_at) VALUES
('20000000-0000-4000-8000-000000000001', 'JP100000000001', '10000000-0000-4000-8000-000000000001', 'SAVINGS', 1250000, 'ACTIVE', CURRENT_DATE),
('20000000-0000-4000-8000-000000000002', 'JP100000000002', '10000000-0000-4000-8000-000000000002', 'FIXED_TERM', 2500000, 'ACTIVE', DATE_SUB(CURRENT_DATE, INTERVAL 2 MONTH))
ON DUPLICATE KEY UPDATE balance = VALUES(balance);

INSERT INTO savings_account_details (account_id, annual_interest_rate, minimum_interest_balance) VALUES
('20000000-0000-4000-8000-000000000001', 4.500, 100000)
ON DUPLICATE KEY UPDATE annual_interest_rate = VALUES(annual_interest_rate);

INSERT INTO term_deposit_details (account_id, annual_interest_rate, term_months, maturity_date) VALUES
('20000000-0000-4000-8000-000000000002', 6.000, 6, DATE_ADD(DATE_SUB(CURRENT_DATE, INTERVAL 2 MONTH), INTERVAL 6 MONTH))
ON DUPLICATE KEY UPDATE annual_interest_rate = VALUES(annual_interest_rate);

INSERT INTO bank_transactions (id, account_id, type, amount, description, occurred_at) VALUES
('30000000-0000-4000-8000-000000000001', '20000000-0000-4000-8000-000000000001', 'DEPOSIT', 1250000, 'Abono inicial de demostración', NOW()),
('30000000-0000-4000-8000-000000000002', '20000000-0000-4000-8000-000000000002', 'DEPOSIT', 2500000, 'Abono inicial de demostración', NOW())
ON DUPLICATE KEY UPDATE description = VALUES(description);