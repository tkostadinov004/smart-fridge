package bg.sofia.uni.fmi.smartfridge.dto.output.payment;

import java.math.BigDecimal;

/**
 * Spending in one category this month.
 */
public record CategorySpendDTO(
        String category,
        BigDecimal amount) {
}
