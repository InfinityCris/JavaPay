package cl.javapay.model;

public record Customer(String id, String fullName, String email, String phone) {
    public Customer {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("El identificador del cliente es obligatorio.");
        if (fullName == null || fullName.isBlank()) throw new IllegalArgumentException("El nombre es obligatorio.");
        if (email == null || email.isBlank()) throw new IllegalArgumentException("El correo es obligatorio.");
        if (phone == null || phone.isBlank()) throw new IllegalArgumentException("El teléfono es obligatorio.");
        fullName = fullName.trim();
        email = email.trim().toLowerCase();
        phone = phone.trim();
    }

    @Override
    public String toString() {
        return fullName + " · " + email;
    }
}