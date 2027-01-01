package bg.sofia.uni.fmi.smartfridge.dto.output.payment;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;

/**
 * Wallet, budgets, spending breakdown and recent payments.
 */
@Schema(description = "Response body containing the wallet, the budgets, the spending and the recent payments of a household.")
public record MoneyOverviewDTO(
        @Schema(description = "Wallet of the household.", requiredMode = Schema.RequiredMode.REQUIRED)
        WalletDTO wallet,
        @Schema(description = "Spent today, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal spentToday,
        @Schema(description = "Budget for one day, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal dailyBudget,
        @Schema(description = "Spent this month, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal spentThisMonth,
        @Schema(description = "Budget for one month, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal monthlyBudget,
        @Schema(description = "Spending this month by category, highest first.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<CategorySpendDTO> byCategory,
        @Schema(description = "Spending of the last months, oldest first.", requiredMode = Schema.RequiredMode.REQUIRED)
        List<MonthSpendDTO> byMonth,
        @Schema(description = "The last 100 payment operations, newest first.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<PaymentDetailsDTO> payments) {
}
