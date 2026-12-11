package cl.javapay.ui;

import cl.javapay.exception.BankingException;
import cl.javapay.model.*;
import cl.javapay.repository.BankRepository;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.control.cell.PropertyValueFactory;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

public final class DashboardController {
    private final BankRepository repository;
    private final ObservableList<BankAccount> accounts = FXCollections.observableArrayList();
    private FilteredList<BankAccount> filteredAccounts;

    @FXML private TableView<BankAccount> accountTable;
    @FXML private TableColumn<BankAccount, String> numberColumn;
    @FXML private TableColumn<BankAccount, String> typeColumn;
    @FXML private TableColumn<BankAccount, String> customerColumn;
    @FXML private TableColumn<BankAccount, String> statusColumn;
    @FXML private TableColumn<BankAccount, String> balanceColumn;
    @FXML private TableColumn<BankAccount, String> interestColumn;
    @FXML private TextField searchField;
    @FXML private ComboBox<String> typeFilter;
    @FXML private Label countValue;
    @FXML private Label balanceValue;
    @FXML private Label interestValue;

    public DashboardController(BankRepository repository) {
        this.repository = repository;
    }

    @FXML
    private void initialize() {
        numberColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getAccountNumber()));
        typeColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getType().displayName()));
        customerColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getCustomer().fullName()));
        statusColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(c.getValue().getStatus().displayName()));
        balanceColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(Formatters.clp(c.getValue().getBalance())));
        interestColumn.setCellValueFactory(c -> new javafx.beans.property.SimpleStringProperty(Formatters.clp(c.getValue().calculateMonthlyInterest())));
        statusColumn.setCellFactory(column -> new TableCell<>() {
            @Override protected void updateItem(String status, boolean empty) {
                super.updateItem(status, empty);
                if (empty || status == null) {
                    setText(null);
                    getStyleClass().removeAll("status-active", "status-frozen", "status-closed");
                } else {
                    setText(status);
                    getStyleClass().removeAll("status-active", "status-frozen", "status-closed");
                    getStyleClass().add(switch (status) {
                        case "Activa" -> "status-active";
                        case "Congelada" -> "status-frozen";
                        default -> "status-closed";
                    });
                }
            }
        });
        typeFilter.setItems(FXCollections.observableArrayList(
                "Todos", AccountType.SAVINGS.displayName(), AccountType.FIXED_TERM.displayName()));
        typeFilter.getSelectionModel().selectFirst();
        filteredAccounts = new FilteredList<>(accounts, account -> true);
        accountTable.setItems(filteredAccounts);
        searchField.textProperty().addListener((observable, oldValue, newValue) -> applyFilter());
        typeFilter.valueProperty().addListener((observable, oldValue, newValue) -> applyFilter());
        accountTable.setPlaceholder(new Label("No hay cuentas. Crea una para comenzar."));
        refresh();
    }

    @FXML private void onNewAccount() { openAccountForm(null); }

    @FXML
    private void onEditAccount() {
        BankAccount selected = selectedAccount();
        if (selected == null) return;
        if (!selected.isEditable()) {
            UiAlerts.error(owner(), "Cuenta cerrada", "Una cuenta cerrada no se puede editar.");
            return;
        }
        openAccountForm(selected);
    }

    @FXML
    private void onDeleteAccount() {
        BankAccount selected = selectedAccount();
        if (selected == null) return;
        if (!UiAlerts.confirm(owner(), "Eliminar cuenta",
                "¿Eliminar la cuenta " + selected.getAccountNumber() + "? No se podrán eliminar cuentas con movimientos ni cuentas cerradas.")) return;
        try {
            repository.deleteAccount(selected);
            refresh();
        } catch (BankingException ex) {
            UiAlerts.error(owner(), "No se pudo eliminar", ex.getMessage());
        }
    }

    @FXML private void onManageCustomers() { openCustomerManager(); }
    @FXML private void onRefresh() { refresh(); }

    @FXML
    private void onDeposit() {
        BankAccount selected = selectedAccount();
        if (selected == null) return;
        requestAmount("Abonar", amount -> {
            repository.deposit(selected, amount, "Abono manual");
            refresh();
        });
    }

    @FXML
    private void onWithdraw() {
        BankAccount selected = selectedAccount();
        if (selected == null) return;
        requestAmount("Girar", amount -> {
            repository.withdraw(selected, amount, "Giro manual");
            refresh();
        });
    }

    @FXML
    private void onApplyInterest() {
        BankAccount selected = selectedAccount();
        if (selected == null) return;
        try {
            BigDecimal amount = repository.applyMonthlyInterest(selected);
            refresh();
            UiAlerts.info(owner(), "Intereses abonados",
                    "Se abonaron " + Formatters.clp(amount) + " a la cuenta " + selected.getAccountNumber() + ".");
        } catch (BankingException ex) {
            UiAlerts.error(owner(), "No se pudieron abonar los intereses", ex.getMessage());
        }
    }

    @FXML
    private void onAdvanceStatus() {
        BankAccount selected = selectedAccount();
        if (selected == null) return;
        AccountStatus next = selected.getStatus().next();
        if (next == null) {
            UiAlerts.error(owner(), "Estado final", "La cuenta ya está cerrada.");
            return;
        }
        if (!UiAlerts.confirm(owner(), "Cambiar estado",
                "Cambiar la cuenta a estado " + next.displayName() + "?")) return;
        try {
            repository.advanceStatus(selected);
            refresh();
        } catch (BankingException ex) {
            UiAlerts.error(owner(), "No se pudo cambiar el estado", ex.getMessage());
        }
    }

    @FXML
    private void onTransactionHistory() {
        BankAccount selected = selectedAccount();
        if (selected == null) return;
        try {
            List<BankTransaction> transactions = repository.getTransactions(selected.getId());
            TextArea content = new TextArea();
            content.setEditable(false);
            content.setWrapText(true);
            if (transactions.isEmpty()) {
                content.setText("Esta cuenta todavía no tiene movimientos.");
            } else {
                DateTimeFormatter date = DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm");
                StringBuilder text = new StringBuilder();
                for (BankTransaction transaction : transactions) {
                    text.append(transaction.occurredAt().format(date)).append("  |  ")
                            .append(transaction.type().displayName()).append("  |  ")
                            .append(Formatters.clp(transaction.amount())).append(System.lineSeparator())
                            .append(transaction.description()).append(System.lineSeparator())
                            .append(System.lineSeparator());
                }
                content.setText(text.toString());
            }
            Dialog<Void> dialog = new Dialog<>();
            dialog.setTitle("Historial de " + selected.getAccountNumber());
            dialog.initOwner(owner());
            dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
            dialog.getDialogPane().setContent(new VBox(content));
            dialog.getDialogPane().setPrefSize(600, 420);
            dialog.showAndWait();
        } catch (BankingException ex) {
            UiAlerts.error(owner(), "No se pudo abrir el historial", ex.getMessage());
        }
    }

    private void requestAmount(String action, java.util.function.Consumer<BigDecimal> onAmount) {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle(action + " en cuenta");
        dialog.setHeaderText(action + " en " + accountTable.getSelectionModel().getSelectedItem().getAccountNumber());
        dialog.setContentText("Monto en pesos:");
        dialog.initOwner(owner());
        dialog.showAndWait().ifPresent(raw -> {
            try {
                BigDecimal amount = MoneyParser.clp(raw, "Monto");
                if (amount.signum() <= 0) throw new IllegalArgumentException("El monto debe ser mayor que cero.");
                onAmount.accept(amount);
            } catch (BankingException | IllegalArgumentException ex) {
                UiAlerts.error(owner(), "No se pudo registrar el movimiento", ex.getMessage());
            }
        });
    }

    private void openAccountForm(BankAccount account) {
        Stage stage = new Stage();
        AccountFormController controller = new AccountFormController(repository, account, this::refresh, stage);
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/account-form.fxml"));
            loader.setController(controller);
            Parent root = loader.load();
            Scene scene = new Scene(root);
            scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/styles/app.css")).toExternalForm());
            stage.initOwner(owner());
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle(account == null ? "Nueva cuenta" : "Editar cuenta");
            stage.setScene(scene);
            stage.setMinWidth(520);
            stage.showAndWait();
        } catch (IOException ex) {
            UiAlerts.error(owner(), "No se pudo abrir el formulario", ex.getMessage());
        }
    }

    private void openCustomerManager() {
        Stage stage = new Stage();
        CustomerManagerController controller = new CustomerManagerController(repository, stage);
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("/fxml/customer-manager.fxml"));
            loader.setController(controller);
            Parent root = loader.load();
            Scene scene = new Scene(root);
            scene.getStylesheets().add(Objects.requireNonNull(getClass().getResource("/styles/app.css")).toExternalForm());
            stage.initOwner(owner());
            stage.initModality(Modality.APPLICATION_MODAL);
            stage.setTitle("Clientes JavaPay");
            stage.setScene(scene);
            stage.setMinWidth(720);
            stage.setMinHeight(480);
            stage.showAndWait();
            refresh();
        } catch (IOException ex) {
            UiAlerts.error(owner(), "No se pudo abrir clientes", ex.getMessage());
        }
    }

    private void refresh() {
        try {
            accounts.setAll(repository.getAccounts());
            updateMetrics();
            applyFilter();
        } catch (BankingException ex) {
            UiAlerts.error(owner(), "No se pudieron cargar las cuentas", ex.getMessage());
        }
    }

    private void updateMetrics() {
        BigDecimal balance = accounts.stream().map(BankAccount::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal interest = accounts.stream().filter(a -> a.getStatus() == AccountStatus.ACTIVE)
                .map(BankAccount::calculateMonthlyInterest).reduce(BigDecimal.ZERO, BigDecimal::add);
        countValue.setText(Integer.toString(accounts.size()));
        balanceValue.setText(Formatters.clp(balance));
        interestValue.setText(Formatters.clp(interest));
    }

    private void applyFilter() {
        if (filteredAccounts == null) return;
        String search = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        String selectedType = typeFilter.getValue();
        filteredAccounts.setPredicate(account -> {
            boolean matchesText = search.isEmpty()
                    || account.getAccountNumber().toLowerCase(Locale.ROOT).contains(search)
                    || account.getCustomer().fullName().toLowerCase(Locale.ROOT).contains(search)
                    || account.getCustomer().email().toLowerCase(Locale.ROOT).contains(search);
            boolean matchesType = selectedType == null || selectedType.equals("Todos")
                    || account.getType().displayName().equals(selectedType);
            return matchesText && matchesType;
        });
    }

    private BankAccount selectedAccount() {
        BankAccount selected = accountTable.getSelectionModel().getSelectedItem();
        if (selected == null) UiAlerts.error(owner(), "Selecciona una cuenta", "Elige una fila de la tabla para continuar.");
        return selected;
    }

    private javafx.stage.Window owner() {
        return accountTable == null || accountTable.getScene() == null ? null : accountTable.getScene().getWindow();
    }
}