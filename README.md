# JavaPay

Aplicación de escritorio en Java para administrar clientes, cuentas bancarias y abonos de intereses. Está construida con Java 21, JavaFX, arquitectura MVC, Repository/DAO y MySQL.

> JavaPay es un proyecto educativo y demostrativo. No procesa pagos reales ni debe almacenar datos bancarios reales.

## Funciones

- Registro, búsqueda, edición y eliminación de clientes y cuentas.
- Cuentas de ahorro con interés anual sobre el saldo que supera el mínimo configurado.
- Depósitos a plazo con interés anual y fecha de vencimiento.
- Abonos y giros con validación de saldo y estado.
- Abono de intereses mensual, con control para impedir más de un abono por cuenta y mes.
- Estados secuenciales: Activa, Congelada y Cerrada.
- Historial de movimientos por cuenta.
- Panel con cantidad de cuentas, saldo total e interés mensual estimado.
- Persistencia en MySQL mediante consultas parametrizadas.
- Esquema relacional y datos ficticios de demostración en sql/.

## Requisitos

- JDK 21
- Apache Maven 3.9 o superior
- MySQL 8.0 o superior, o Docker con Docker Compose

## Preparar MySQL

1. Inicia MySQL.
2. Ejecuta sql/schema.sql con una cuenta que pueda crear la base de datos y el usuario de aplicación.
3. Opcionalmente, ejecuta sql/sample-data.sql para cargar clientes y cuentas ficticias.
4. Configura la conexión con variables de entorno:

| Variable | Valor predeterminado |
| --- | --- |
| JAVAPAY_DB_URL | jdbc:mysql://localhost:3306/javapay?serverTimezone=America/Santiago&useSSL=false&allowPublicKeyRetrieval=true |
| JAVAPAY_DB_USER | javapay_app |
| JAVAPAY_DB_PASSWORD | change-this-password (configuración local inicial) |

Para una instalación local, el script crea la base javapay y un usuario inicial con la clave change-this-password. Cámbiala y define la nueva clave en JAVAPAY_DB_PASSWORD antes de usar la aplicación. Para conexiones remotas, configura TLS y reemplaza los parámetros locales de conexión.

## Ejecutar

Opcionalmente, inicia MySQL y carga los datos ficticios de demostración con Docker Compose:

    docker compose up -d

Con Compose, configura la clave local del contenedor y ejecuta la aplicación:

    $env:JAVAPAY_DB_USER = "javapay_app"
    $env:JAVAPAY_DB_PASSWORD = "javapay-local-password"
    mvn clean javafx:run

Si usas MySQL instalado directamente, configura la clave de tu usuario:

    $env:JAVAPAY_DB_PASSWORD = "tu-clave-local"

La URL local predeterminada y el usuario javapay_app ya están configurados. Desde la raíz del repositorio, ejecuta:

    mvn clean javafx:run

## Ejecutar pruebas

Ejecuta las pruebas unitarias y la verificación de compilación con:

    mvn verify

Las pruebas cubren las fórmulas de interés, plazos, validaciones de montos, operaciones del repositorio y estados de cuenta. Los casos del repositorio usan un DAO en memoria; no requieren que MySQL esté iniciado.

## Reglas de negocio

- La tasa anual se ingresa como porcentaje: 5 representa 5 %.
- El interés mensual se calcula como saldo elegible por tasa anual dividido por 1200 y se redondea al peso más cercano.
- La cuenta de ahorro solo genera interés sobre la parte del saldo que excede su mínimo configurado.
- El depósito a plazo no permite giros antes de su fecha de vencimiento.
- Los movimientos requieren cuentas activas. El saldo nunca puede quedar negativo.
- Cada cuenta solo puede recibir un abono de intereses por mes.
- Los estados avanzan de Activa a Congelada y luego a Cerrada. Para cerrar una cuenta, primero debe quedar con saldo cero. Una cuenta cerrada no se puede editar ni eliminar.
- Una cuenta con movimientos no se puede eliminar; conserva su historial.

## Arquitectura

    src/main/java/cl/javapay/
      App.java
      config/       configuración de conexión
      dao/          contrato DAO y consultas JDBC
      db/           fábrica de conexiones
      exception/    errores de dominio y persistencia
      model/        clientes, cuentas, estados y movimientos
      repository/   operaciones usadas por los controladores
      ui/           controladores JavaFX
    src/main/resources/
      fxml/         vistas
      styles/       hoja de estilos
    sql/
      schema.sql
      sample-data.sql
    docs/
      architecture.md
      erd.md

Los controladores JavaFX llaman al BankRepository; el repositorio coordina las reglas de negocio y el contrato BankingDao; JdbcBankingDao implementa la persistencia MySQL. El modelo usa una clase abstracta, dos subtipos de cuenta y el contrato InterestBearing.

## Base de datos y seguridad

- Las operaciones SQL usan PreparedStatement.
- Las credenciales se leen desde variables de entorno. El repositorio incluye valores predeterminados solo para la demostración local; cámbialos fuera de ese entorno y no agregues credenciales personales.
- sql/schema.sql está pensado para desarrollo local. Ajusta el usuario, contraseña y permisos según tu entorno.
- Los datos del script de ejemplo son ficticios. No uses información personal o financiera real.

## Modelo de datos y normalización

El diagrama entidad-relación, las claves, las cardinalidades y la explicación de primera, segunda y tercera forma normal están en [docs/erd.md](docs/erd.md). El esquema ejecutable es [sql/schema.sql](sql/schema.sql), y los datos demostrativos están en [sql/sample-data.sql](sql/sample-data.sql).

## Repositorio público

El código está disponible en GitHub: https://github.com/InfinityCris/JavaPay

Para clonar el proyecto y conservar el historial Git:

    git clone https://github.com/InfinityCris/JavaPay.git
    cd JavaPay

## Licencia

Este proyecto se distribuye bajo la licencia MIT. Consulta LICENSE.

