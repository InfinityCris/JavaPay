# Modelo entidad-relación

```
mermaid
erDiagram
    CUSTOMERS ||--o{ ACCOUNTS : owns
    ACCOUNTS ||--o| SAVINGS_ACCOUNT_DETAILS : specializes
    ACCOUNTS ||--o| TERM_DEPOSIT_DETAILS : specializes
    ACCOUNTS ||--o{ BANK_TRANSACTIONS : records

    CUSTOMERS {
        char id PK
        varchar full_name
        varchar email UK
        varchar phone
    }
    ACCOUNTS {
        char id PK
        varchar account_number UK
        char customer_id FK
        enum type
        decimal balance
        enum status
        date opened_at
    }
    SAVINGS_ACCOUNT_DETAILS {
        char account_id PK_FK
        decimal annual_interest_rate
        decimal minimum_interest_balance
    }
    TERM_DEPOSIT_DETAILS {
        char account_id PK_FK
        decimal annual_interest_rate
        int term_months
        date maturity_date
    }
    BANK_TRANSACTIONS {
        char id PK
        char account_id FK
        enum type
        decimal amount
        varchar description
        datetime occurred_at
    }
```

Los detalles específicos de cada subtipo se separan de la tabla común accounts. Las claves foráneas mantienen la integridad entre clientes, cuentas y movimientos.
