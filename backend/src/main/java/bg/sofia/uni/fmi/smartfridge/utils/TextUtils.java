package bg.sofia.uni.fmi.smartfridge.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

public final class TextUtils {

    private TextUtils() {
    }

    /**
     * Formats an amount of money, for example {@code 1,50 €}.
     *
     * @param amount the amount
     * @return the amount with two decimals, a decimal comma and the euro sign
     */
    public static String money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " €";
    }

    /**
     * Formats a quantity without trailing zeros, for example {@code 1,5 l}.
     *
     * @param quantity the quantity
     * @param unit     the unit
     * @return the quantity with a decimal comma, followed by the unit
     */
    public static String quantity(BigDecimal quantity, String unit) {
        BigDecimal plain = quantity.signum() == 0 ? BigDecimal.ZERO : quantity.stripTrailingZeros();
        return plain.toPlainString().replace('.', ',') + " " + unit;
    }

    /**
     * Formats a date as {@code dd.MM.yyyy}.
     *
     * @param date the date
     * @return the formatted date
     */
    public static String date(LocalDate date) {
        return "%02d.%02d.%d".formatted(date.getDayOfMonth(), date.getMonthValue(), date.getYear());
    }

    /**
     * Returns the short code under which an order is shown to people.
     *
     * @param orderId the id of the order
     * @return the last 8 characters of the id in upper case
     */
    public static String orderCode(UUID orderId) {
        return orderId.toString().substring(28).toUpperCase(Locale.ROOT);
    }

    /**
     * Makes sure a text ends with a full stop.
     *
     * @param text the text
     * @return the text, with a full stop appended if it does not end with one
     */
    public static String sentence(String text) {
        return text.endsWith(".") ? text : text + ".";
    }

    /**
     * Shortens a text to a maximum length, ending it with an ellipsis if it was cut.
     *
     * @param text the text
     * @param max  the maximum length
     * @return the text if it fits, otherwise its first {@code max - 1} characters followed by {@code …}
     */
    public static String limit(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }
}
