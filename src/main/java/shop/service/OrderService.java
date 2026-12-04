package shop.service;

import shop.db.Database;
import shop.model.*;

import java.util.List;

public class OrderService {
    private final Database db;
    private final PaymentService payments = new PaymentService();

    public OrderService(Database db) { this.db = db; }

    /**
     * Turns the cart into an order. Stock check, simulated payment, order rows, stock reduction and
     * cart clearing share one transaction: either all happen or none do.
     *
     * @param expectedTotal the total the customer saw; the order is refused if prices or cart changed
     */
    public int placeOrder(int userId, String address, PaymentService.Method method, String paymentDetail,
                          long expectedTotal) {
        if (address.trim().isEmpty()) throw new ShopException("Delivery address is required.");
        return db.transaction(c -> {
            List<CartItem> items = CartService.items(c, userId);
            if (items.isEmpty()) throw new ShopException("Your cart is empty.");
            for (CartItem i : items) {
                if (!i.active()) throw new ShopException(i.name() + " is no longer available. Remove it from the cart.");
                if (i.quantity() > i.stock())
                    throw new ShopException("Not enough stock for " + i.name() + " (" + i.stock() + " left).");
            }
            long total = CartService.total(items);
            if (total != expectedTotal)
                throw new ShopException("Your cart or a price has changed. Review the cart and try again.");
            String ref = payments.pay(method, paymentDetail, total);
            Database.update(c, "INSERT INTO orders(user_id,total,payment_method,payment_ref,address) VALUES (?,?,?,?,?)",
                    userId, total, method.name(), ref, address.trim());
            int orderId = Database.query(c, "SELECT last_insert_rowid()", rs -> rs.getInt(1)).get(0);
            for (CartItem i : items) {
                Database.update(c, "INSERT INTO order_items VALUES (?,?,?,?,?)",
                        orderId, i.productId(), i.name(), i.price(), i.quantity());
                Database.update(c, "UPDATE products SET stock=stock-? WHERE id=?", i.quantity(), i.productId());
            }
            Database.update(c, "DELETE FROM cart_items WHERE user_id=?", userId);
            return orderId;
        });
    }

    /** @param userId a customer's id, or 0 for every order (admin) */
    public List<Order> history(int userId) {
        return db.query("""
                SELECT o.*, u.username FROM orders o JOIN users u ON u.id=o.user_id
                WHERE ?=0 OR o.user_id=? ORDER BY o.id DESC""",
                rs -> new Order(rs.getInt("id"), rs.getString("username"), rs.getLong("total"),
                        rs.getString("status"), rs.getString("payment_method"), rs.getString("payment_ref"),
                        rs.getString("address"), rs.getString("created_at")),
                userId, userId);
    }

    public List<OrderItem> items(int orderId) {
        return db.query("SELECT product_name,unit_price,quantity FROM order_items WHERE order_id=?",
                rs -> new OrderItem(rs.getString(1), rs.getLong(2), rs.getInt(3)), orderId);
    }

    /** Allowed moves: PLACED to SHIPPED or CANCELLED, SHIPPED to DELIVERED. Cancelling restocks. */
    public void updateStatus(int orderId, String newStatus) {
        db.transaction(c -> {
            String old = Database.query(c, "SELECT status FROM orders WHERE id=?", rs -> rs.getString(1), orderId)
                    .stream().findFirst().orElseThrow(() -> new ShopException("Order not found."));
            boolean allowed = (old.equals("PLACED") && (newStatus.equals("SHIPPED") || newStatus.equals("CANCELLED")))
                    || (old.equals("SHIPPED") && newStatus.equals("DELIVERED"));
            if (!allowed) throw new ShopException("An order cannot move from " + old + " to " + newStatus + ".");
            Database.update(c, "UPDATE orders SET status=? WHERE id=?", newStatus, orderId);
            if (newStatus.equals("CANCELLED")) {
                Database.update(c, """
                        UPDATE products SET stock = stock +
                          (SELECT SUM(quantity) FROM order_items WHERE order_id=? AND product_id=products.id)
                        WHERE id IN (SELECT product_id FROM order_items WHERE order_id=?)""", orderId, orderId);
            }
            return null;
        });
    }

    public Stats stats(int lowStockLimit) {
        return db.query("""
                SELECT (SELECT COUNT(*) FROM users WHERE role='CUSTOMER'),
                       (SELECT COUNT(*) FROM products WHERE active=1),
                       (SELECT COUNT(*) FROM orders),
                       (SELECT COALESCE(SUM(total),0) FROM orders WHERE status<>'CANCELLED'),
                       (SELECT COUNT(*) FROM products WHERE active=1 AND stock<=?)""",
                rs -> new Stats(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getLong(4), rs.getInt(5)),
                lowStockLimit).get(0);
    }
}
