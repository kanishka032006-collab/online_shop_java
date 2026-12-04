package shop.ui;

import shop.model.*;
import shop.service.ShopException;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/** Admin dashboard: summary, products and stock, categories, orders. */
public class AdminFrame extends JFrame {
    private static final int LOW_STOCK = 5;

    private final Services services;
    private final JPanel cards = new JPanel(new GridLayout(1, 0, 10, 10));
    private final DefaultTableModel lowModel = Ui.model("Product", "Category", "In stock");
    private final DefaultTableModel productModel = Ui.model("ID", "Product", "Category", "Price", "Stock", "Listed");
    private final DefaultTableModel categoryModel = Ui.model("Category");
    private final DefaultTableModel orderModel =
            Ui.model("Order #", "Customer", "Date", "Total", "Payment", "Status");
    private final JTable products = Ui.table(productModel);
    private final JTable categories = Ui.table(categoryModel);
    private final JTable orders = Ui.table(orderModel);

    private List<Product> allProducts = List.of();
    private List<Category> allCategories = List.of();
    private List<Order> allOrders = List.of();

    public AdminFrame(Services services, User admin) {
        super("Online Shop - Admin Dashboard");
        this.services = services;
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        JTabbedPane tabs = new JTabbedPane();
        JPanel low = Ui.page(new JLabel("Low stock (" + LOW_STOCK + " units or fewer)"),
                new JScrollPane(Ui.table(lowModel)), null);
        JPanel dashboard = Ui.page(cards, low, Ui.row(Ui.button("Refresh", this::reload)));
        tabs.addTab("Dashboard", dashboard);
        tabs.addTab("Products & stock", Ui.page(null, new JScrollPane(products), Ui.row(
                Ui.button("Add product", () -> editProduct(null)),
                Ui.button("Edit", () -> editProduct(selectedProduct())),
                Ui.button("Adjust stock", this::adjustStock),
                Ui.button("Remove from shop", () -> setListed(false)),
                Ui.button("Restore", () -> setListed(true)))));
        tabs.addTab("Categories", Ui.page(null, new JScrollPane(categories), Ui.row(
                Ui.button("Add", this::addCategory), Ui.button("Rename", this::renameCategory),
                Ui.button("Delete", this::deleteCategory))));
        tabs.addTab("Orders", Ui.page(null, new JScrollPane(orders), Ui.row(
                Ui.button("View details", this::viewOrder),
                Ui.button("Mark shipped", () -> setStatus("SHIPPED")),
                Ui.button("Mark delivered", () -> setStatus("DELIVERED")),
                Ui.button("Cancel order", () -> setStatus("CANCELLED")))));
        tabs.addChangeListener(e -> Ui.run(this, this::reload));

        JPanel header = new JPanel(new BorderLayout());
        header.add(Ui.row(new JLabel("Administrator: " + admin.username())), BorderLayout.WEST);
        header.add(Ui.row(Ui.button("Logout", () -> {
            dispose();
            new LoginFrame(services).setVisible(true);
        })), BorderLayout.EAST);
        setContentPane(Ui.page(header, tabs, null));
        setSize(900, 560);
        setLocationRelativeTo(null);
        reload();
    }

    private void reload() {
        Stats s = services.orders.stats(LOW_STOCK);
        cards.removeAll();
        card("Customers", String.valueOf(s.customers()));
        card("Listed products", String.valueOf(s.products()));
        card("Orders", String.valueOf(s.orders()));
        card("Revenue", Money.format(s.revenue()));
        card("Low stock", String.valueOf(s.lowStock()));
        cards.revalidate();
        cards.repaint();

        allProducts = services.catalog.search("", 0, true);
        productModel.setRowCount(0);
        lowModel.setRowCount(0);
        for (Product p : allProducts) {
            productModel.addRow(new Object[]{p.id(), p.name(), p.categoryName(), Money.format(p.price()),
                    p.stock(), p.active() ? "Yes" : "No"});
            if (p.active() && p.stock() <= LOW_STOCK)
                lowModel.addRow(new Object[]{p.name(), p.categoryName(), p.stock()});
        }
        allCategories = services.catalog.categories();
        categoryModel.setRowCount(0);
        allCategories.forEach(c -> categoryModel.addRow(new Object[]{c.name()}));
        allOrders = services.orders.history(0);
        orderModel.setRowCount(0);
        for (Order o : allOrders)
            orderModel.addRow(new Object[]{o.id(), o.customer(), o.createdAt(), Money.format(o.total()),
                    o.paymentMethod(), o.status()});
    }

    private void card(String title, String value) {
        JLabel v = new JLabel(value, SwingConstants.CENTER);
        v.setFont(v.getFont().deriveFont(Font.BOLD, 22f));
        v.setBorder(BorderFactory.createEmptyBorder(8, 4, 12, 4));
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createTitledBorder(title));
        p.add(v);
        cards.add(p);
    }

    private Product selectedProduct() {
        return allProducts.get(Ui.selected(products));
    }

    private void editProduct(Product p) {
        if (allCategories.isEmpty()) throw new ShopException("Add a category first.");
        JTextField name = new JTextField(p == null ? "" : p.name(), 22);
        JTextField description = new JTextField(p == null ? "" : p.description(), 22);
        JTextField price = new JTextField(p == null ? "" : Money.plain(p.price()), 22);
        JTextField stock = new JTextField(p == null ? "0" : String.valueOf(p.stock()), 22);
        JComboBox<Category> category = new JComboBox<>(allCategories.toArray(new Category[0]));
        if (p != null)
            allCategories.stream().filter(c -> c.id() == p.categoryId()).forEach(category::setSelectedItem);
        JPanel form = Ui.form("Name", name, "Category", category, "Description", description,
                "Price (₹)", price, "Stock", stock);
        while (Ui.confirmForm(this, p == null ? "Add product" : "Edit product", form)) {
            try {
                services.catalog.saveProduct(p == null ? 0 : p.id(), ((Category) category.getSelectedItem()).id(),
                        name.getText(), description.getText(), Money.parse(price.getText()),
                        Integer.parseInt(stock.getText().trim()));
                reload();
                return;
            } catch (NumberFormatException | ArithmeticException e) {
                Ui.info(this, "Enter a price with up to 2 decimals and a whole number for stock.");
            } catch (ShopException e) {
                Ui.info(this, e.getMessage());
            }
        }
    }

    private void adjustStock() {
        Product p = selectedProduct();
        JSpinner delta = new JSpinner(new SpinnerNumberModel(10, -100000, 100000, 1));
        if (Ui.confirmForm(this, p.name(), Ui.form("Current stock", new JLabel(String.valueOf(p.stock())),
                "Add (negative to subtract)", delta))) {
            services.catalog.adjustStock(p.id(), (Integer) delta.getValue());
            reload();
        }
    }

    private void setListed(boolean listed) {
        services.catalog.setActive(selectedProduct().id(), listed);
        reload();
    }

    private void addCategory() {
        String name = JOptionPane.showInputDialog(this, "New category name");
        if (name != null) {
            services.catalog.addCategory(name);
            reload();
        }
    }

    private void renameCategory() {
        Category c = allCategories.get(Ui.selected(categories));
        String name = JOptionPane.showInputDialog(this, "New name", c.name());
        if (name != null) {
            services.catalog.renameCategory(c.id(), name);
            reload();
        }
    }

    private void deleteCategory() {
        Category c = allCategories.get(Ui.selected(categories));
        if (JOptionPane.showConfirmDialog(this, "Delete " + c.name() + "?", "Confirm",
                JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            services.catalog.deleteCategory(c.id());
            reload();
        }
    }

    private void viewOrder() {
        Order o = allOrders.get(Ui.selected(orders));
        Ui.showOrder(this, o, services.orders.items(o.id()));
    }

    private void setStatus(String status) {
        services.orders.updateStatus(allOrders.get(Ui.selected(orders)).id(), status);
        reload();
    }
}
