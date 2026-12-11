# Arquitectura JavaPay

## Capas

- **Vista:** archivos FXML y app.css.
- **Controlador:** controladores JavaFX que reciben acciones, validan entradas y refrescan las vistas.
- **Modelo:** cliente, cuentas tipadas, estados y movimientos. BankAccount es abstracta; SavingsAccount y FixedTermAccount implementan InterestBearing.
- **Repository:** BankRepository es la única puerta de entrada de los controladores a los datos y reglas de uso.
- **DAO:** BankingDao define el contrato. JdbcBankingDao implementa las consultas parametrizadas y transacciones SQL.
- **Base de datos:** MySQL, con tablas para clientes, cuentas, detalles de subtipos y movimientos.

## Flujo de una operación

Ejemplo: depositar en una cuenta.

1. El usuario selecciona una cuenta e ingresa un monto en la vista.
2. DashboardController obtiene el dato y llama a BankRepository.deposit.
3. El repositorio valida que el monto sea positivo y construye un movimiento.
4. El DAO bloquea la cuenta, revisa su estado y actualiza el saldo e historial en una transacción JDBC.
5. El controlador vuelve a cargar los datos del repositorio y JavaFX actualiza la tabla y los indicadores.

## Interés

InterestBearing declara calculateMonthlyInterest(). Cada subtipo aporta una regla:

- SavingsAccount: interés sobre la parte del saldo superior al mínimo configurado.
- FixedTermAccount: interés sobre todo el saldo durante el plazo pactado.

El repositorio crea un movimiento INTEREST_CREDIT y el DAO evita más de un abono para la misma cuenta en el mismo mes.