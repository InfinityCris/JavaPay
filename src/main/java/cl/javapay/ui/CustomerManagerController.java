package cl.javapay.ui;

import cl.javapay.exception.BankingException;
import cl.javapay.model.Customer;
import cl.javapay.repository.BankRepository;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.util.Objects;

public final class CustomerManagerController {
    private final BankRepository repository;
    private final Stage stage;
    private final ObservableList<Customer> customers = FXCollections.observableArrayList();

    @FXML private TableView<Customer> customerTable;
    @FXML private TableColumn<Customer, String> nameColumn;
    @FXML private TableColumn<Customer, String> emailColumn;
    @FXML private TableColumn<Customer, String> phoneColumn;

    public CustomerManagerController(BankRepository repository, Stage stage) {
        this.repository = repository;
        this.stage = stage;
    }

    @FXML
    private void initialize() {
        nameColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().fullName()));
        emailColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().email()));
        phoneColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().phone()));
        customerTable.setItems(customers);
        customerTable.setPlaceholder(new Label("No hay clientes registrados."));
        refresh();
    }

    @FXML private void onNew() { openForm(null); }

    @FXML
    private void onEdit() {
        Customer selected = selected();
        if (selected != null) openForm(selected);
    }

    @FXML
    private void onDelete() {
        Customer selected = selected();
        if (selected == null) return;
        if (!UiAlerts.confirm(stage, "Eliminar cliente", "¿Eliminar a " + selected.fullName()
                + "? Solo se puede eliminar si no tiene cuentas asociadas.")) return;
        try {
            repository.deleteCustomer(selected);
            refresh();
        } catch (BankingException ex) {
            UiAlerts.error(stage, "No se pudo eliminar el cliente", ex.getMessage());
        }
    }

    @FXML private void onClose() { stage.close(); }

    private void openForm(Customer customer) {
        Stage dialog = new Stage();
        CustomerFormController controller = new CustomerFormController(repository, customer,
                saved -> refresh(), dialog);
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/customer-form.fxml"));
            loader.setController(controller);
            Parent root = loader.load();
            Scene scene = new Scene(root);
            scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/styles/app.css")).toExternalForm());
            dialog.initOwner(stage);
            dialog.initModality(Modality.APPLICATION_MODAL);
            dialog.setTitle(customer == null ? "Nuevo cliente" : "Editar cliente");
            dialog.setScene(scene);
            dialog.showAndWait();
        } catch (IOException ex) {
            UiAlerts.error(stage, "No se pudo abrir el formulario", ex.getMessage());
        }
    }

    private void refresh() {
        try {
            customers.setAll(repository.getCustomers());
        } catch (BankingException ex) {
            UiAlerts.error(stage, "No se pudieron cargar los clientes", ex.getMessage());
        }
    }

    private Customer selected() {
        Customer selected = customerTable.getSelectionModel().getSelectedItem();
        if (selected == null) UiAlerts.error(stage, "Selecciona un cliente", "Elige una fila de la tabla para continuar.");
        return selected;
    }
}