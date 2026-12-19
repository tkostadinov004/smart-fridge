package bg.sofia.uni.fmi.smartfridge.dto.output.policy;

import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;
import bg.sofia.uni.fmi.smartfridge.model.policy.AutonomyLevel;
import bg.sofia.uni.fmi.smartfridge.model.policy.GroupingMode;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.product.Allergen;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * The household's rules, payment method and all merchants.
 */
public record PolicyDetailsDTO(
        AutonomyLevel autonomyLevel,
        BigDecimal semiAutoLimit,
        BigDecimal orderLimit,
        BigDecimal dailyBudget,
        BigDecimal monthlyBudget,
        int maxPriceIncreasePct,
        GroupingMode groupingMode,
        int groupMinItems,
        BigDecimal groupMinTotal,
        int reviewWindowMinutes,
        boolean instantDelivery,
        LocalDate vacationUntil,
        boolean mandateActive,
        Instant mandateGivenAt,
        PaymentType paymentType,
        String cardLabel,
        Set<Long> allowedMerchantIds,
        Set<Category> allowedCategories,
        Set<Allergen> avoidedAllergens,
        List<MerchantDetailsDTO> merchants) {

    public static PolicyDetailsDTO from(Policy policy, List<MerchantDetailsDTO> merchants) {
        return new PolicyDetailsDTO(policy.getAutonomyLevel(), policy.getSemiAutoLimit(), policy.getOrderLimit(),
                policy.getDailyBudget(), policy.getMonthlyBudget(), policy.getMaxPriceIncreasePct(),
                policy.getGroupingMode(), policy.getGroupMinItems(), policy.getGroupMinTotal(),
                policy.getReviewWindowMinutes(), policy.isInstantDelivery(), policy.getVacationUntil(),
                policy.isMandateActive(), policy.getMandateGivenAt(), policy.getPaymentType(), policy.getCardLabel(),
                Set.copyOf(policy.getAllowedMerchantIds()), Set.copyOf(policy.getAllowedCategories()),
                Set.copyOf(policy.getAvoidedAllergens()), merchants);
    }
}
