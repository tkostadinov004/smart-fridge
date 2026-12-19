package bg.sofia.uni.fmi.smartfridge.utils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public final class TextUtils {

    private TextUtils() {
    }

    public static String money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " €";
    }

    public static String quantity(BigDecimal quantity, String unit) {
        BigDecimal plain = quantity.signum() == 0 ? BigDecimal.ZERO : quantity.stripTrailingZeros();
        return plain.toPlainString().replace('.', ',') + " " + unit;
    }

    public static String date(LocalDate date) {
        return "%02d.%02d.%d".formatted(date.getDayOfMonth(), date.getMonthValue(), date.getYear());
    }

    public static String sentence(String text) {
        return text.endsWith(".") ? text : text + ".";
    }

    public static String limit(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }
}
