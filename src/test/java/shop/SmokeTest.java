package shop;

import shop.db.Database;
import shop.model.*;
import shop.service.*;
import shop.service.PaymentService.Method;
import shop.ui.Services;

import java.io.File;
import java.util.concurrent.*;

/** Plain-Java end-to-end test of the backend (no test library needed). */
public class SmokeTest {
    private static int passed;

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        passed++;
        System.out.println("PASS  " + what);
    }

    private static void refused(Runnable r, String what) {
        try {
            r.run();
        } catch (ShopException e) {
            check(true, what + " -> " + e.getMessage());
            return;
        }
        throw new AssertionError("Not refused: " + what);
    }

    public static void main(String[] args) throws Exception {
        File file = File.createTempFile("shop-test", ".db");
        file.deleteOnExit();
        Services s = new Services(new Database(file.getPath()));

        check(s.auth.login("admin", "admin123".toCharArray()).isAdmin(), "admin login");
        s.auth.register("asha", "secret1".toCharArray(), "Asha Rao", "asha@example.com", "Pune");
        User u = s.auth.login("ASHA", "secret1".toCharArray());
        check(!u.isAdmin(), "register and login");
        refused(() -> s.auth.login("asha", "wrong".toCharArray()), "wrong password");
        refused(() -> s.auth.register("asha", "secret1".toCharArray(), "A", "b@c.com", ""), "duplicate user");

        check(s.catalog.categories().size() == 4, "categories");
        check(s.catalog.search("", 0, false).size() == 10, "listing");
        check(s.catalog.search("java", 0, false).size() == 1, "search");
        check(s.catalog.search("%", 0, false).isEmpty(), "wildcard is searched literally");

        Product mouse = s.catalog.search("Wireless Mouse", 0, false).get(0);
        Product charger = s.catalog.search("USB-C", 0, false).get(0);
        s.cart.add(u.id(), mouse.id(), 2);
        s.cart.add(u.id(), charger.id(), 1);
        refused(() -> s.cart.add(u.id(), charger.id(), 4), "cart above stock");
        s.cart.remove(u.id(), charger.id());
        check(s.cart.items(u.id()).size() == 1, "add and remove cart items");
        long total = 2 * mouse.price();

        refused(() -> s.orders.placeOrder(u.id(), "Pune", Method.CARD, "4111111111110000", total), "declined card");
        refused(() -> s.orders.placeOrder(u.id(), "Pune", Method.COD, "", total - 1), "stale total");
        check(s.cart.items(u.id()).size() == 1 && s.orders.history(u.id()).isEmpty(), "failed checkout changes nothing");
        int id = s.orders.placeOrder(u.id(), "Pune", Method.UPI, "asha@upi", total);
        check(s.cart.items(u.id()).isEmpty(), "cart cleared after order");
        check(s.orders.history(u.id()).get(0).total() == total, "order history");
        check(s.orders.items(id).get(0).quantity() == 2, "order items");
        check(stock(s, "Wireless Mouse") == 38, "stock reduced");

        s.orders.updateStatus(id, "CANCELLED");
        check(stock(s, "Wireless Mouse") == 40, "cancel restocks");
        refused(() -> s.orders.updateStatus(id, "CANCELLED"), "double cancel");

        s.catalog.adjustStock(charger.id(), -3);   // one unit left
        s.auth.register("ravi", "secret1".toCharArray(), "Ravi", "ravi@example.com", "Delhi");
        User r = s.auth.login("ravi", "secret1".toCharArray());
        s.cart.add(u.id(), charger.id(), 1);
        s.cart.add(r.id(), charger.id(), 1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        int wins = 0;
        for (Future<Boolean> f : pool.invokeAll(java.util.List.<Callable<Boolean>>of(
                () -> buy(s, u, charger.price()), () -> buy(s, r, charger.price())))) {
            if (f.get()) wins++;
        }
        pool.shutdown();
        check(wins == 1 && stock(s, "USB-C") == 0, "last unit sold only once");

        refused(() -> s.catalog.deleteCategory(1), "delete non-empty category");
        s.catalog.addCategory("Toys");
        refused(() -> s.catalog.addCategory("toys"), "duplicate category");
        s.catalog.setActive(mouse.id(), false);
        check(s.catalog.search("Wireless Mouse", 0, false).isEmpty(), "removed product is hidden");
        check(s.orders.stats(5).revenue() == charger.price(), "dashboard revenue excludes cancelled");
        System.out.println("\nAll " + passed + " checks passed.");
    }

    private static boolean buy(Services s, User u, long total) {
        try {
            s.orders.placeOrder(u.id(), "x", Method.COD, "", total);
            return true;
        } catch (ShopException e) {
            return false;
        }
    }

    private static int stock(Services s, String name) {
        return s.catalog.search(name, 0, true).get(0).stock();
    }
}
