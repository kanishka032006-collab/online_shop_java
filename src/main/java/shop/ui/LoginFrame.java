package shop.ui;

import shop.model.User;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;

public class LoginFrame extends JFrame {
    private final Services services;
    private final JTextField username = new JTextField(18);
    private final JPasswordField password = new JPasswordField(18);

    public LoginFrame(Services services) {
        super("Online Shop - Login");
        this.services = services;
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JLabel title = new JLabel("Online Shopping Management System", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 18f));
        JButton login = Ui.button("Login", this::login);
        JPanel buttons = new JPanel();
        buttons.add(login);
        buttons.add(Ui.button("Register", this::register));

        JPanel page = Ui.page(title, Ui.form("Username", username, "Password", password), buttons);
        page.setBorder(BorderFactory.createEmptyBorder(20, 30, 14, 30));
        setContentPane(page);
        getRootPane().setDefaultButton(login);
        pack();
        setLocationRelativeTo(null);
    }

    private void login() {
        char[] secret = password.getPassword();
        try {
            User user = services.auth.login(username.getText(), secret);
            JFrame next = user.isAdmin() ? new AdminFrame(services, user) : new ShopFrame(services, user);
            next.setVisible(true);
            dispose();
        } finally {
            Arrays.fill(secret, '\0');
        }
    }

    private void register() {
        JTextField user = new JTextField(20), name = new JTextField(20), email = new JTextField(20),
                address = new JTextField(20);
        JPasswordField pass = new JPasswordField(20), again = new JPasswordField(20);
        JPanel form = Ui.form("Username", user, "Password", pass, "Confirm password", again,
                "Full name", name, "Email", email, "Address", address);
        // Reopen with the typed values until registration succeeds or is cancelled.
        while (Ui.confirmForm(this, "Create account", form)) {
            try {
                if (!Arrays.equals(pass.getPassword(), again.getPassword()))
                    throw new shop.service.ShopException("Passwords do not match.");
                services.auth.register(user.getText(), pass.getPassword(), name.getText(), email.getText(),
                        address.getText());
                Ui.info(this, "Account created. You can now log in.");
                username.setText(user.getText().trim());
                password.requestFocusInWindow();
                return;
            } catch (shop.service.ShopException e) {
                JOptionPane.showMessageDialog(this, e.getMessage(), "Registration", JOptionPane.WARNING_MESSAGE);
            }
        }
    }
}
