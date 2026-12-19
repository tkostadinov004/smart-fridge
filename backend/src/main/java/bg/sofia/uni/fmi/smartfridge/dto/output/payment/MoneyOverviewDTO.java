package bg.sofia.uni.fmi.smartfridge.dto.output.payment;

import java.math.BigDecimal;
import java.util.List;

/**
 * Wallet, budgets, spending breakdown and recent payments.
 */
public record MoneyOverviewDTO(
        WalletDTO wallet,
        BigDecimal spentToday,
        BigDecimal dailyBudget,
        BigDecimal spentThisMonth,
        BigDecimal monthlyBudget,
        List<CategorySpendDTO> byCategory,
        List<MonthSpendDTO> byMonth,
        List<PaymentDetailsDTO> payments) {
}
