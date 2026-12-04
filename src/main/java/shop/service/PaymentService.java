package shop.service;

import java.util.UUID;

/**
 * SIMULATED payment. Nothing is charged, no network is used and no card or UPI detail is stored.
 * Test failures: a card number ending in 0000, or a UPI ID starting with "fail".
 */
public class PaymentService {
    public enum Method {
        CARD("Card (simulated)"), UPI("UPI (simulated)"), COD("Cash on Delivery");

        private final String label;
        Method(String label) { this.label = label; }
        @Override public String toString() { return label; }
    }

    /** Returns a fake transaction reference, or throws if the payment is "declined". */
    public String pay(Method method, String detail, long amount) {
        if (amount <= 0) throw new ShopException("Nothing to pay.");
        String value = detail == null ? "" : detail.replaceAll("\\s", "");
        switch (method) {
            case CARD -> {
                if (!value.matches("\\d{16}")) throw new ShopException("Enter a 16-digit test card number.");
                if (value.endsWith("0000")) throw new ShopException("Payment declined (simulated).");
            }
            case UPI -> {
                if (!value.matches("[\\w.\\-]+@\\w+")) throw new ShopException("Enter a UPI ID such as name@bank.");
                if (value.toLowerCase().startsWith("fail")) throw new ShopException("Payment declined (simulated).");
            }
            case COD -> { }
        }
        return "SIM-" + method + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }
}
