package shop.model;

/** A logged-in account. */
public record User(int id, String username, String fullName, String email, String address, String role) {
    public boolean isAdmin() { return "ADMIN".equals(role); }
}
