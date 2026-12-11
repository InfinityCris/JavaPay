package cl.javapay.config;

public record DatabaseConfig(String url, String user, String password) {
    public static DatabaseConfig fromEnvironment() {
        return new DatabaseConfig(
                valueOrDefault("JAVAPAY_DB_URL",
                        "jdbc:mysql://localhost:3306/javapay?serverTimezone=America/Santiago&useSSL=false&allowPublicKeyRetrieval=true"),
                valueOrDefault("JAVAPAY_DB_USER", "javapay_app"),
                valueOrDefault("JAVAPAY_DB_PASSWORD", "change-this-password")
        );
    }

    private static String valueOrDefault(String key, String fallback) {
        String value = System.getenv(key);
        return value == null ? fallback : value;
    }
}