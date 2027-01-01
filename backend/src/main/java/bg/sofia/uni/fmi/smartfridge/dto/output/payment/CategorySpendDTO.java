package bg.sofia.uni.fmi.smartfridge.dto.output.payment;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Spending in one category this month.
 */
@Schema(description = "Response body containing the spending in one category this month.")
public record CategorySpendDTO(
        @Schema(description = "Display name of the category.", requiredMode = Schema.RequiredMode.REQUIRED)
        String category,
        @Schema(description = "Spent amount, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal amount) {
}
