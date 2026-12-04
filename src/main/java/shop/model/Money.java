package shop.model;

import java.math.BigDecimal;

/** Converts between stored paise and rupee text. */
public final class Money {
    private Money() {}

    public static String format(long paise) {
        return String.format("₹%,d.%02d", paise / 100, paise % 100);
    }

    public static String plain(long paise) {
        return BigDecimal.valueOf(paise, 2).toPlainString();
    }

    /** Throws NumberFormatException or ArithmeticException for invalid input. */
    public static long parse(String rupees) {
        return new BigDecimal(rupees.trim()).movePointRight(2).longValueExact();
    }
}
