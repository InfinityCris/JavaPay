# Modelo entidad-relación y normalización

JavaPay separa clientes, cuentas, detalles propios de cada tipo de cuenta y movimientos. El esquema físico completo está en `sql/schema.sql`; `sql/sample-data.sql` contiene datos ficticios para probar la aplicación.

## MER

```mermaid
erDiagram
    CUSTOMERS ||--o{ ACCOUNTS : owns
    ACCOUNTS ||--o| SAVINGS_ACCOUNT_DETAILS : specializes_as_savings
    ACCOUNTS ||--o| TERM_DEPOSIT_DETAILS : specializes_as_term_deposit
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

## Tablas, claves y relaciones

| Tabla | Clave primaria | Datos principales y propósito |
|---|---|---|
| `customers` | `id` | Nombre, correo y teléfono. `email` es único para evitar registrar dos veces el mismo correo. |
| `accounts` | `id` | Número único, titular (`customer_id`), tipo, saldo, estado y fecha de apertura. |
| `savings_account_details` | `account_id` | Tasa anual y mínimo que debe superar una cuenta de ahorro para generar interés. La clave también referencia `accounts.id`. |
| `term_deposit_details` | `account_id` | Tasa anual, plazo en meses y vencimiento de un depósito a plazo. La clave también referencia `accounts.id`. |
| `bank_transactions` | `id` | Cuenta, tipo, monto positivo, descripción y fecha de cada abono, giro o abono de intereses. |

Relaciones:

- Un cliente puede tener cero o muchas cuentas; cada cuenta pertenece a un solo cliente.
- Una cuenta puede tener cero o muchos movimientos; cada movimiento pertenece a una sola cuenta.
- Una cuenta puede tener un registro de detalles de ahorro o uno de depósito a plazo, según `accounts.type`.
- La aplicación crea los detalles del subtipo correcto. MySQL no tiene una restricción declarativa que compare `accounts.type` con las dos tablas de detalles; esa regla se aplica en `JdbcBankingDao`.

## Normalización

La estructura está organizada hasta tercera forma normal (3FN) bajo las dependencias funcionales descritas aquí.

### Primera forma normal (1FN)

- Cada campo almacena un valor atómico, por ejemplo un correo, una tasa o un monto.
- Cada fila representa una entidad o un movimiento individual.
- No se guardan listas de cuentas dentro de un cliente ni listas de transacciones dentro de una cuenta; se usan filas relacionadas por claves foráneas.

### Segunda forma normal (2FN)

- Las tablas tienen claves primarias de una sola columna (`id` o `account_id`).
- Por ello, los demás atributos dependen de la clave completa y no de una parte de una clave compuesta.
- En las tablas de detalles, tasa y parámetros dependen del `account_id` de ese subtipo.

### Tercera forma normal (3FN)

- En `customers`, los datos personales dependen del cliente y se guardan una sola vez.
- En `accounts`, los datos operativos dependen de la cuenta; no se repiten nombre, correo ni teléfono del cliente.
- Las tasas y parámetros específicos se mantienen en las tablas de detalles correspondientes, no como columnas que quedarían vacías para el otro tipo.
- Cada movimiento se guarda en `bank_transactions` y referencia la cuenta, en vez de repetir datos del titular o de la cuenta.
- En cada tabla, los atributos no clave dependen de la clave primaria y no de otro atributo no clave.

Las claves foráneas mantienen la relación entre entidades. Las restricciones `UNIQUE` evitan duplicados; las restricciones `CHECK` controlan montos, tasas y plazos permitidos.

## Regla de vencimiento

JavaPay calcula `maturity_date` a partir de `opened_at` y `term_months` al abrir o editar un depósito a plazo. El esquema también guarda la fecha de vencimiento para consultarla directamente al validar los giros. La aplicación actualiza ambos datos juntos; una versión futura podría calcular el vencimiento al consultar si se quisiera evitar guardar ese valor derivado.

