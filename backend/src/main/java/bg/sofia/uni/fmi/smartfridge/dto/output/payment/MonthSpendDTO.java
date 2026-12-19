package bg.sofia.uni.fmi.smartfridge.dto.output.payment;

import java.math.BigDecimal;

/**
 * Spending in one month.
 */
public record MonthSpendDTO(
        String month,
        BigDecimal amount) {
}
