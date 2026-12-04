package shop.model;

public record CartItem(int productId, String name, long price, int quantity, int stock, boolean active) {
    public long subtotal() { return price * quantity; }
}
