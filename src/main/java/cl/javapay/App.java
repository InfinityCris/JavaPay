package cl.javapay;

import cl.javapay.config.DatabaseConfig;
import cl.javapay.dao.JdbcBankingDao;
import cl.javapay.db.ConnectionFactory;
import cl.javapay.repository.BankRepository;
import cl.javapay.ui.DashboardController;
import cl.javapay.ui.UiAlerts;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.Objects;

public final class App extends Application {
    @Override
    public void start(Stage stage) throws IOException {
        BankRepository repository = new BankRepository(
                new JdbcBankingDao(new ConnectionFactory(DatabaseConfig.fromEnvironment())));
        try {
            repository.ping();
        } catch (RuntimeException ex) {
            UiAlerts.error(stage, "No se pudo iniciar JavaPay", ex.getMessage()
                    + System.lineSeparator() + System.lineSeparator()
                    + "Ejecuta sql/schema.sql y revisa las variables JAVAPAY_DB_URL, JAVAPAY_DB_USER y JAVAPAY_DB_PASSWORD.");
            Platform.exit();
            return;
        }

        FXMLLoader loader = new FXMLLoader(App.class.getResource("/fxml/dashboard.fxml"));
        loader.setController(new DashboardController(repository));
        Scene scene = new Scene(loader.load(), 1120, 720);
        scene.getStylesheets().add(Objects.requireNonNull(
                App.class.getResource("/styles/app.css")).toExternalForm());
        stage.setTitle("JavaPay | Gestión bancaria");
        stage.setMinWidth(960);
        stage.setMinHeight(640);
        stage.setScene(scene);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}