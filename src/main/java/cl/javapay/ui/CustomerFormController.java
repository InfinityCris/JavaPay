package cl.javapay.ui;

import cl.javapay.exception.BankingException;
import cl.javapay.model.Customer;
import cl.javapay.repository.BankRepository;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.stage.Stage;

import java.util.function.Consumer;

public final class CustomerFormController {
    private final BankRepository repository;
    private final Customer current;
    private final Consumer<Customer> onSaved;
    private final Stage stage;

    @FXML private Label titleLabel;
    @FXML private TextField nameField;
    @FXML private TextField emailField;
    @FXML private TextField phoneField;
    @FXML private Label messageLabel;

    public CustomerFormController(BankRepository repository, Customer current,
                                  Consumer<Customer> onSaved, Stage stage) {
        this.repository = repository;
        this.current = current;
        this.onSaved = onSaved;
        this.stage = stage;
    }

    @FXML
    private void initialize() {
        titleLabel.setText(current == null ? "Nuevo cliente" : "Editar cliente");
        if (current != null) {
            nameField.setText(current.fullName());
            emailField.setText(current.email());
            phoneField.setText(current.phone());
        }
    }

    @FXML
    private void onSave() {
        try {
            Customer saved = current == null
                    ? repository.createCustomer(nameField.getText(), emailField.getText(), phoneField.getText())
                    : repository.updateCustomer(current.id(), nameField.getText(), emailField.getText(), phoneField.getText());
            onSaved.accept(saved);
            stage.close();
        } catch (BankingException | IllegalArgumentException ex) {
            messageLabel.setText(ex.getMessage());
        }
    }

    @FXML private void onCancel() { stage.close(); }
}