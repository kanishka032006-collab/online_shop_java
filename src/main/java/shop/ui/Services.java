package shop.ui;

import shop.db.Database;
import shop.service.*;

public class Services {
    public final AuthService auth;
    public final CatalogService catalog;
    public final CartService cart;
    public final OrderService orders;

    public Services(Database db) {
        auth = new AuthService(db);
        catalog = new CatalogService(db);
        cart = new CartService(db);
        orders = new OrderService(db);
    }
}
