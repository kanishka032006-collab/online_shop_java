package shop.service;

/** An error whose message can be shown to the user. */
public class ShopException extends RuntimeException {
    public ShopException(String message) { super(message); }
    public ShopException(String message, Throwable cause) { super(message, cause); }
}
