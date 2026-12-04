package shop.service;

import shop.db.Database;
import shop.model.Category;
import shop.model.Product;

import java.util.List;

/** Categories, product listing, search and stock. */
public class CatalogService {
    private final Database db;

    public CatalogService(Database db) { this.db = db; }

    public List<Category> categories() {
        return db.query("SELECT id,name FROM categories ORDER BY name",
                rs -> new Category(rs.getInt(1), rs.getString(2)));
    }

    public void addCategory(String name) {
        db.update("INSERT INTO categories(name) VALUES (?)", checkCategoryName(name, 0));
    }

    public void renameCategory(int id, String name) {
        db.update("UPDATE categories SET name=? WHERE id=?", checkCategoryName(name, id), id);
    }

    public void deleteCategory(int id) {
        if (!db.query("SELECT 1 FROM products WHERE category_id=? LIMIT 1", rs -> 1, id).isEmpty())
            throw new ShopException("This category has products. Move them to another category first.");
        db.update("DELETE FROM categories WHERE id=?", id);
    }

    private String checkCategoryName(String name, int ownId) {
        String clean = name.trim();
        if (clean.isEmpty()) throw new ShopException("Category name is required.");
        if (!db.query("SELECT 1 FROM categories WHERE name=? AND id<>?", rs -> 1, clean, ownId).isEmpty())
            throw new ShopException("That category already exists.");
        return clean;
    }

    /** @param categoryId 0 for all categories; @param includeInactive true for the admin view */
    public List<Product> search(String text, int categoryId, boolean includeInactive) {
        String like = "%" + text.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        return db.query("""
                SELECT p.*, c.name AS category_name FROM products p JOIN categories c ON c.id=p.category_id
                WHERE (p.name LIKE ? ESCAPE '\\' OR p.description LIKE ? ESCAPE '\\')
                  AND (?=0 OR p.category_id=?) AND (?=1 OR p.active=1)
                ORDER BY p.name""",
                rs -> new Product(rs.getInt("id"), rs.getInt("category_id"), rs.getString("category_name"),
                        rs.getString("name"), rs.getString("description"), rs.getLong("price"),
                        rs.getInt("stock"), rs.getInt("active") == 1),
                like, like, categoryId, categoryId, includeInactive ? 1 : 0);
    }

    /** Inserts when id is 0, otherwise updates. */
    public void saveProduct(int id, int categoryId, String name, String description, long price, int stock) {
        if (name.trim().isEmpty()) throw new ShopException("Product name is required.");
        if (price <= 0) throw new ShopException("Price must be greater than zero.");
        if (stock < 0) throw new ShopException("Stock cannot be negative.");
        if (id == 0) {
            db.update("INSERT INTO products(category_id,name,description,price,stock) VALUES (?,?,?,?,?)",
                    categoryId, name.trim(), description.trim(), price, stock);
        } else {
            db.update("UPDATE products SET category_id=?,name=?,description=?,price=?,stock=? WHERE id=?",
                    categoryId, name.trim(), description.trim(), price, stock, id);
        }
    }

    /** Adds (or, if negative, subtracts) units in one statement so concurrent sales are not overwritten. */
    public void adjustStock(int productId, int delta) {
        if (db.update("UPDATE products SET stock=stock+? WHERE id=? AND stock+?>=0", delta, productId, delta) == 0)
            throw new ShopException("Stock cannot go below zero.");
    }

    /** Products are hidden rather than deleted, so order history stays intact. */
    public void setActive(int productId, boolean active) {
        db.update("UPDATE products SET active=? WHERE id=?", active ? 1 : 0, productId);
    }
}
