package cl.javapay.ui;

import cl.javapay.exception.BankingException;
import cl.javapay.model.*;
import cl.javapay.repository.BankRepository;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public final class AccountFormController {
    private final BankRepository repository;
    private final BankAccount current;
    private final Runnable onSaved;
    private final Stage stage;

    @FXML private Label titleLabel;
    @FXML private Label accountNumberLabel;
    @FXML private ComboBox<Customer> customerCombo;
    @FXML private ComboBox<AccountType> typeCombo;
    @FXML private TextField rateField;
    @FXML private VBox savingsFields;
    @FXML private TextField minimumBalanceField;
    @FXML private VBox termFields;
    @FXML private TextField termMonthsField;
    @FXML private Label messageLabel;

    public AccountFormController(BankRepository repository, BankAccount current, Runnable onSaved, Stage stage) {
        this.repository = repository;
        this.current = current;
        this.onSaved = onSaved;
        this.stage = stage;
    }

    @FXML
    private void initialize() {
        titleLabel.setText(current == null ? "Abrir una cuenta" : "Editar cuenta");
        accountNumberLabel.setText(current == null ? "Se asignará al guardar" : current.getAccountNumber());
        typeCombo.setItems(FXCollections.observableArrayList(AccountType.values()));
        customerCombo.setItems(FXCollections.observableArrayList(repository.getCustomers()));
        typeCombo.getSelectionModel().selectedItemProperty().addListener((o, oldValue, newValue) -> showTypeFields(newValue));
        if (current == null) {
            typeCombo.getSelectionModel().select(AccountType.SAVINGS);
            rateField.setText("4.5");
            minimumBalanceField.setText("0");
            termMonthsField.setText("6");
        } else {
            typeCombo.getSelectionModel().select(current.getType());
            customerCombo.getSelectionModel().select(current.getCustomer());
            rateField.setText(current.getAnnualInterestRate().stripTrailingZeros().toPlainString());
            if (current instanceof SavingsAccount savings) {
                minimumBalanceField.setText(savings.getMinimumInterestBalance().toPlainString());
            } else if (current instanceof FixedTermAccount term) {
                termMonthsField.setText(Integer.toString(term.getTermMonths()));
            }
            typeCombo.setDisable(true);
        }
        showTypeFields(typeCombo.getValue());
    }

    @FXML
    private void onNewCustomer() {
        Stage customerStage = new Stage();
        CustomerFormController controller = new CustomerFormController(repository, null, customer -> {
            customerCombo.setItems(FXCollections.observableArrayList(repository.getCustomers()));
            customerCombo.getSelectionModel().select(customer);
        }, customerStage);
        showCustomerForm(customerStage, controller);
    }

    @FXML
    private void onSave() {
        try {
            Customer owner = customerCombo.getValue();
            if (owner == null) throw new IllegalArgumentException("Selecciona un cliente o crea uno nuevo.");
            BigDecimal rate = MoneyParser.rate(rateField.getText());
            if (current == null) {
                if (typeCombo.getValue() == AccountType.SAVINGS) {
                    repository.createSavingsAccount(owner.id(), rate,
                            MoneyParser.clp(minimumBalanceField.getText(), "Saldo mínimo"));
                } else {
                    repository.createFixedTermAccount(owner.id(), rate,
                            MoneyParser.integer(termMonthsField.getText(), "Plazo"));
                }
            } else {
                BigDecimal minimum = current instanceof SavingsAccount
                        ? MoneyParser.clp(minimumBalanceField.getText(), "Saldo mínimo") : BigDecimal.ZERO;
                int months = current instanceof FixedTermAccount
                        ? MoneyParser.integer(termMonthsField.getText(), "Plazo") : 0;
                repository.updateAccount(current, owner.id(), rate, minimum, months);
            }
            onSaved.run();
            stage.close();
        } catch (BankingException | IllegalArgumentException ex) {
            messageLabel.setText(ex.getMessage());
        }
    }

    @FXML private void onCancel() { stage.close(); }

    private void showTypeFields(AccountType type) {
        boolean savings = type == AccountType.SAVINGS;
        savingsFields.setVisible(savings);
        savingsFields.setManaged(savings);
        termFields.setVisible(!savings);
        termFields.setManaged(!savings);
    }

    private void showCustomerForm(Stage customerStage, CustomerFormController controller) {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/customer-form.fxml"));
            loader.setController(controller);
            Parent root = loader.load();
            Scene scene = new Scene(root);
            scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/styles/app.css")).toExternalForm());
            customerStage.initOwner(stage);
            customerStage.initModality(Modality.APPLICATION_MODAL);
            customerStage.setTitle("Nuevo cliente");
            customerStage.setScene(scene);
            customerStage.showAndWait();
        } catch (IOException ex) {
            UiAlerts.error(stage, "No se pudo abrir el cliente", ex.getMessage());
        }
    }
}