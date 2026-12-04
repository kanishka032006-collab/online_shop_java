package shop.ui;

import shop.model.*;
import shop.service.CartService;
import shop.service.PaymentService;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/** Customer window: products, cart and order history. */
public class ShopFrame extends JFrame {
    private final Services services;
    private final User user;

    private final JTextField search = new JTextField(20);
    private final JComboBox<Category> category = new JComboBox<>();
    private final JSpinner quantity = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    private final DefaultTableModel productModel = Ui.model("Product", "Category", "Description", "Price", "In stock");
    private final DefaultTableModel cartModel = Ui.model("Product", "Price", "Quantity", "Subtotal", "Note");
    private final DefaultTableModel orderModel = Ui.model("Order #", "Date", "Total", "Payment", "Status");
    private final JTable products = Ui.table(productModel);
    private final JTable cart = Ui.table(cartModel);
    private final JTable orders = Ui.table(orderModel);
    private final JLabel totalLabel = new JLabel();
    private final JTabbedPane tabs = new JTabbedPane();

    private List<Product> shownProducts = List.of();
    private List<CartItem> cartItems = List.of();
    private List<Order> history = List.of();

    public ShopFrame(Services services, User user) {
        super("Online Shop - " + user.fullName());
        this.services = services;
        this.user = user;
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        category.addItem(new Category(0, "All categories"));
        services.catalog.categories().forEach(category::addItem);
        category.addActionListener(e -> Ui.run(this, this::loadProducts));
        search.addActionListener(e -> Ui.run(this, this::loadProducts));
        products.getColumnModel().getColumn(2).setPreferredWidth(220);

        tabs.addTab("Products", Ui.page(
                Ui.row(new JLabel("Search"), search, category, Ui.button("Search", this::loadProducts),
                        Ui.button("Clear", () -> {
                            search.setText("");
                            category.setSelectedIndex(0);
                            loadProducts();
                        })),
                new JScrollPane(products),
                Ui.row(new JLabel("Quantity"), quantity, Ui.button("Add to cart", this::addToCart))));
        totalLabel.setFont(totalLabel.getFont().deriveFont(Font.BOLD, 15f));
        tabs.addTab("Cart", Ui.page(null, new JScrollPane(cart),
                Ui.row(Ui.button("Change quantity", this::changeQuantity), Ui.button("Remove", this::removeItem),
                        Ui.button("Checkout", this::checkout), totalLabel)));
        tabs.addTab("Order history", Ui.page(null, new JScrollPane(orders),
                Ui.row(Ui.button("View details", this::viewOrder))));
        // Reload on every tab change so admin edits show up.
        tabs.addChangeListener(e -> Ui.run(this, this::reload));

        JPanel header = new JPanel(new BorderLayout());
        header.add(Ui.row(new JLabel("Signed in as " + user.username())), BorderLayout.WEST);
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
        loadProducts();
        loadCart();
        loadOrders();
    }

    private void loadProducts() {
        Category chosen = (Category) category.getSelectedItem();
        shownProducts = services.catalog.search(search.getText(), chosen == null ? 0 : chosen.id(), false);
        productModel.setRowCount(0);
        for (Product p : shownProducts)
            productModel.addRow(new Object[]{p.name(), p.categoryName(), p.description(), Money.format(p.price()),
                    p.stock() == 0 ? "Out of stock" : p.stock()});
    }

    private void loadCart() {
        cartItems = services.cart.items(user.id());
        cartModel.setRowCount(0);
        for (CartItem i : cartItems)
            cartModel.addRow(new Object[]{i.name(), Money.format(i.price()), i.quantity(), Money.format(i.subtotal()),
                    !i.active() ? "Unavailable" : i.quantity() > i.stock() ? "Only " + i.stock() + " left" : ""});
        totalLabel.setText("   Total: " + Money.format(CartService.total(cartItems)));
        tabs.setTitleAt(1, "Cart (" + cartItems.stream().mapToInt(CartItem::quantity).sum() + ")");
    }

    private void loadOrders() {
        history = services.orders.history(user.id());
        orderModel.setRowCount(0);
        for (Order o : history)
            orderModel.addRow(new Object[]{o.id(), o.createdAt(), Money.format(o.total()), o.paymentMethod(), o.status()});
    }

    private void addToCart() {
        Product p = shownProducts.get(Ui.selected(products));
        services.cart.add(user.id(), p.id(), (Integer) quantity.getValue());
        loadCart();
        Ui.info(this, p.name() + " added to your cart.");
    }

    private void changeQuantity() {
        CartItem item = cartItems.get(Ui.selected(cart));
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(item.quantity(), 1, 999, 1));
        if (Ui.confirmForm(this, item.name(), Ui.form("Quantity", spinner))) {
            services.cart.setQuantity(user.id(), item.productId(), (Integer) spinner.getValue());
            loadCart();
        }
    }

    private void removeItem() {
        services.cart.remove(user.id(), cartItems.get(Ui.selected(cart)).productId());
        loadCart();
    }

    private void checkout() {
        loadCart();
        if (cartItems.isEmpty()) throw new shop.service.ShopException("Your cart is empty.");
        long total = CartService.total(cartItems);

        JTextField address = new JTextField(user.address(), 24);
        JComboBox<PaymentService.Method> method = new JComboBox<>(PaymentService.Method.values());
        JTextField detail = new JTextField("4111 1111 1111 1111", 24);
        method.addActionListener(e -> {
            PaymentService.Method m = (PaymentService.Method) method.getSelectedItem();
            detail.setText(m == PaymentService.Method.CARD ? "4111 1111 1111 1111"
                    : m == PaymentService.Method.UPI ? "test@upi" : "");
            detail.setEnabled(m != PaymentService.Method.COD);
        });
        JPanel form = Ui.form("Amount", new JLabel(Money.format(total)), "Delivery address", address,
                "Payment method", method, "Card number / UPI ID", detail,
                "", new JLabel("Demo only - do not enter real payment details."));

        if (Ui.confirmForm(this, "Checkout", form)) {
            int id = services.orders.placeOrder(user.id(), address.getText(),
                    (PaymentService.Method) method.getSelectedItem(), detail.getText(), total);
            reload();
            tabs.setSelectedIndex(2);
            Ui.info(this, "Order #" + id + " placed.");
        }
    }

    private void viewOrder() {
        Order o = history.get(Ui.selected(orders));
        Ui.showOrder(this, o, services.orders.items(o.id()));
    }
}
