package shop.service;

import shop.db.Database;
import shop.model.User;

import java.util.List;

public class AuthService {
    private final Database db;

    public AuthService(Database db) { this.db = db; }

    public void register(String username, char[] password, String fullName, String email, String address) {
        username = username.trim();
        fullName = fullName.trim();
        email = email.trim();
        if (!username.matches("[A-Za-z0-9_]{3,20}"))
            throw new ShopException("Username must be 3-20 letters, digits or underscores.");
        if (password.length < 6) throw new ShopException("Password must have at least 6 characters.");
        if (fullName.isEmpty()) throw new ShopException("Full name is required.");
        if (!email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw new ShopException("Enter a valid email address.");
        if (!db.query("SELECT 1 FROM users WHERE username=? OR email=?", rs -> 1, username, email).isEmpty())
            throw new ShopException("That username or email is already registered.");
        db.update("INSERT INTO users(username,password_hash,full_name,email,address) VALUES (?,?,?,?,?)",
                username, PasswordUtil.hash(password), fullName, email, address.trim());
    }

    public User login(String username, char[] password) {
        List<User> found = db.query("SELECT * FROM users WHERE username=?", rs ->
                PasswordUtil.verify(password, rs.getString("password_hash"))
                        ? new User(rs.getInt("id"), rs.getString("username"), rs.getString("full_name"),
                                   rs.getString("email"), rs.getString("address"), rs.getString("role"))
                        : null,
                username.trim());
        if (found.isEmpty() || found.get(0) == null) throw new ShopException("Wrong username or password.");
        return found.get(0);
    }
}
