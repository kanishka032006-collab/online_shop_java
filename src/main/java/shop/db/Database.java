package shop.db;

import shop.service.PasswordUtil;
import shop.service.ShopException;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** JDBC access to the SQLite file: connections, small query helpers, schema and sample data. */
public class Database {
    private final String url;

    public interface RowMapper<T> { T map(ResultSet rs) throws SQLException; }
    public interface Work<T> { T run(Connection c) throws SQLException; }

    public Database(String file) {
        // IMMEDIATE takes the write lock at the start, so two checkouts cannot interleave.
        url = "jdbc:sqlite:" + file + "?foreign_keys=on&busy_timeout=5000&transaction_mode=IMMEDIATE";
        initialise();
    }

    /** Runs work in one transaction; any exception rolls everything back. */
    public <T> T transaction(Work<T> work) {
        try (Connection c = DriverManager.getConnection(url)) {
            c.setAutoCommit(false);
            try {
                T result = work.run(c);
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw new ShopException("Database error: " + e.getMessage(), e);
        }
    }

    public <T> List<T> query(String sql, RowMapper<T> mapper, Object... params) {
        try (Connection c = DriverManager.getConnection(url)) {
            return query(c, sql, mapper, params);
        } catch (SQLException e) {
            throw new ShopException("Database error: " + e.getMessage(), e);
        }
    }

    public int update(String sql, Object... params) {
        try (Connection c = DriverManager.getConnection(url)) {
            return update(c, sql, params);
        } catch (SQLException e) {
            throw new ShopException("Database error: " + e.getMessage(), e);
        }
    }

    public static <T> List<T> query(Connection c, String sql, RowMapper<T> mapper, Object... params) throws SQLException {
        try (PreparedStatement ps = prepare(c, sql, params); ResultSet rs = ps.executeQuery()) {
            List<T> rows = new ArrayList<>();
            while (rs.next()) rows.add(mapper.map(rs));
            return rows;
        }
    }

    public static int update(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = prepare(c, sql, params)) {
            return ps.executeUpdate();
        }
    }

    private static PreparedStatement prepare(Connection c, String sql, Object... params) throws SQLException {
        PreparedStatement ps = c.prepareStatement(sql);
        for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
        return ps;
    }

    private void initialise() {
        String schema;
        try (InputStream in = Database.class.getResourceAsStream("/schema.sql")) {
            if (in == null) throw new ShopException("schema.sql is missing from the classpath");
            schema = new String(in.readAllBytes(), StandardCharsets.UTF_8).replaceAll("(?m)^--.*$", "");
        } catch (IOException e) {
            throw new ShopException("Cannot read schema.sql", e);
        }
        transaction(c -> {
            for (String sql : schema.split(";")) {
                if (!sql.isBlank()) update(c, sql);
            }
            if (query(c, "SELECT 1 FROM users LIMIT 1", rs -> 1).isEmpty()) seed(c);
            return null;
        });
    }

    private void seed(Connection c) throws SQLException {
        update(c, "INSERT INTO users(username,password_hash,full_name,email,role) VALUES (?,?,?,?,'ADMIN')",
                "admin", PasswordUtil.hash("admin123".toCharArray()), "Store Administrator", "admin@shop.local");
        for (String name : new String[]{"Electronics", "Books", "Clothing", "Home & Kitchen"}) {
            update(c, "INSERT INTO categories(name) VALUES (?)", name);
        }
        Object[][] products = {
            {1, "Wireless Mouse", "2.4 GHz, 1600 DPI", 59900, 40},
            {1, "Mechanical Keyboard", "Blue switches, backlit", 249900, 15},
            {1, "Bluetooth Headphones", "30 hour battery", 189900, 25},
            {1, "USB-C Charger", "65 W fast charger", 129900, 4},
            {2, "Effective Java", "Joshua Bloch", 79900, 20},
            {2, "Clean Code", "Robert C. Martin", 69900, 12},
            {3, "Cotton T-Shirt", "Unisex, medium", 39900, 60},
            {3, "Denim Jacket", "Classic blue", 199900, 8},
            {4, "Steel Water Bottle", "1 litre, insulated", 54900, 35},
            {4, "Non-stick Frying Pan", "26 cm", 89900, 0},
        };
        for (Object[] p : products) {
            update(c, "INSERT INTO products(category_id,name,description,price,stock) VALUES (?,?,?,?,?)", p);
        }
    }
}
