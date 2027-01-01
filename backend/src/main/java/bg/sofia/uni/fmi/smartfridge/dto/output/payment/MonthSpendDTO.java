package bg.sofia.uni.fmi.smartfridge.dto.output.payment;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Spending in one month.
 */
@Schema(description = "Response body containing the spending in one month.")
public record MonthSpendDTO(
        @Schema(description = "Month. Format: YYYY-MM.",
                requiredMode = Schema.RequiredMode.REQUIRED, example = "2026-12")
        String month,
        @Schema(description = "Spent amount, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal amount) {
}
