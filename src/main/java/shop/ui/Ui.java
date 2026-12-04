package shop.ui;

import shop.model.Order;
import shop.model.OrderItem;
import shop.model.Money;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/** Small shared Swing helpers. */
final class Ui {
    private Ui() {}

    static JButton button(String text, Runnable action) {
        JButton b = new JButton(text);
        b.addActionListener(e -> run(b, action));
        return b;
    }

    /** Runs an action and shows any failure as a dialog. */
    static void run(Component parent, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException e) {
            JOptionPane.showMessageDialog(parent, e.getMessage(), "Cannot do that", JOptionPane.WARNING_MESSAGE);
        }
    }

    static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message);
    }

    static DefaultTableModel model(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override public boolean isCellEditable(int row, int column) { return false; }
        };
    }

    static JTable table(DefaultTableModel model) {
        JTable t = new JTable(model);
        t.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        t.setRowHeight(26);
        t.getTableHeader().setReorderingAllowed(false);
        return t;
    }

    static int selected(JTable table) {
        int row = table.getSelectedRow();
        if (row < 0) throw new shop.service.ShopException("Select a row first.");
        return table.convertRowIndexToModel(row);
    }

    static JPanel row(Component... parts) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 6));
        for (Component c : parts) p.add(c);
        return p;
    }

    static JPanel page(Component top, Component centre, Component bottom) {
        JPanel p = new JPanel(new BorderLayout(6, 6));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        if (top != null) p.add(top, BorderLayout.NORTH);
        p.add(centre, BorderLayout.CENTER);
        if (bottom != null) p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    /** A two-column label/field form. Arguments alternate: label, component. */
    static JPanel form(Object... pairs) {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 6, 4, 6);
        g.fill = GridBagConstraints.HORIZONTAL;
        for (int i = 0; i < pairs.length; i += 2) {
            g.gridy = i / 2;
            g.gridx = 0;
            g.weightx = 0;
            p.add(new JLabel((String) pairs[i]), g);
            g.gridx = 1;
            g.weightx = 1;
            p.add((Component) pairs[i + 1], g);
        }
        return p;
    }

    static boolean confirmForm(Component parent, String title, JPanel form) {
        return JOptionPane.showConfirmDialog(parent, form, title, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION;
    }

    static void showOrder(Component parent, Order o, List<OrderItem> items) {
        DefaultTableModel m = model("Product", "Price", "Qty", "Subtotal");
        for (OrderItem i : items)
            m.addRow(new Object[]{i.name(), Money.format(i.unitPrice()), i.quantity(),
                    Money.format(i.unitPrice() * i.quantity())});
        JScrollPane scroll = new JScrollPane(table(m));
        scroll.setPreferredSize(new Dimension(520, 180));
        JPanel details = form("Status", new JLabel(o.status()), "Payment reference", new JLabel(o.paymentRef()),
                "Deliver to", new JLabel(o.address()), "Total", new JLabel(Money.format(o.total())));
        JOptionPane.showMessageDialog(parent, page(details, scroll, null), "Order #" + o.id(),
                JOptionPane.PLAIN_MESSAGE);
    }
}
