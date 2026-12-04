package shop;

import shop.db.Database;
import shop.ui.LoginFrame;
import shop.ui.Services;

import javax.swing.*;

public class Main {
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
            } catch (Exception ignored) {
                // The default look and feel works too.
            }
            try {
                new LoginFrame(new Services(new Database(args.length > 0 ? args[0] : "shop.db"))).setVisible(true);
            } catch (RuntimeException e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Cannot start", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
