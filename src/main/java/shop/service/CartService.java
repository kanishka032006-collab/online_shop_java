package shop.service;

import shop.db.Database;
import shop.model.CartItem;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** The cart is stored in the database, so it survives logout and restart. */
public class CartService {
    private final Database db;

    public CartService(Database db) { this.db = db; }

    private static final String ITEMS_SQL = """
            SELECT p.id, p.name, p.price, c.quantity, p.stock, p.active
            FROM cart_items c JOIN products p ON p.id=c.product_id
            WHERE c.user_id=? ORDER BY p.name""";

    public List<CartItem> items(int userId) {
        return db.transaction(c -> items(c, userId));
    }

    static List<CartItem> items(Connection c, int userId) throws SQLException {
        return Database.query(c, ITEMS_SQL, rs -> new CartItem(rs.getInt(1), rs.getString(2), rs.getLong(3),
                rs.getInt(4), rs.getInt(5), rs.getInt(6) == 1), userId);
    }

    public static long total(List<CartItem> items) {
        return items.stream().mapToLong(CartItem::subtotal).sum();
    }

    public void add(int userId, int productId, int quantity) {
        if (quantity < 1) throw new ShopException("Quantity must be at least 1.");
        int current = db.query("SELECT quantity FROM cart_items WHERE user_id=? AND product_id=?",
                rs -> rs.getInt(1), userId, productId).stream().findFirst().orElse(0);
        setQuantity(userId, productId, current + quantity);
    }

    public void setQuantity(int userId, int productId, int quantity) {
        if (quantity < 1) throw new ShopException("Quantity must be at least 1.");
        int stock = db.query("SELECT stock FROM products WHERE id=? AND active=1", rs -> rs.getInt(1), productId)
                .stream().findFirst().orElseThrow(() -> new ShopException("This product is no longer available."));
        if (quantity > stock) throw new ShopException("Only " + stock + " in stock.");
        db.update("""
                INSERT INTO cart_items(user_id,product_id,quantity) VALUES (?,?,?)
                ON CONFLICT(user_id,product_id) DO UPDATE SET quantity=excluded.quantity""",
                userId, productId, quantity);
    }

    public void remove(int userId, int productId) {
        db.update("DELETE FROM cart_items WHERE user_id=? AND product_id=?", userId, productId);
    }
}
