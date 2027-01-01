package bg.sofia.uni.fmi.smartfridge.dto.output.policy;

import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;
import bg.sofia.uni.fmi.smartfridge.model.policy.AutonomyLevel;
import bg.sofia.uni.fmi.smartfridge.model.policy.GroupingMode;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.product.Allergen;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The household's rules, payment method and all merchants.
 */
@Schema(description = "Response body containing the household's rules, its payment method and all merchants.")
public record PolicyDetailsDTO(
        @Schema(description = "How much the system may do on its own.", requiredMode = Schema.RequiredMode.REQUIRED)
        AutonomyLevel autonomyLevel,
        @Schema(description = "Highest order total that proceeds without approval at level SEMI_AUTO, in euro.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal semiAutoLimit,
        @Schema(description = "Highest total of an automatic order, in euro.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal orderLimit,
        @Schema(description = "Budget for one day, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal dailyBudget,
        @Schema(description = "Budget for one month, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal monthlyBudget,
        @Schema(description = "Highest allowed price increase compared to the last purchase, in percent.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        int maxPriceIncreasePct,
        @Schema(description = "Whether low products are ordered right away (IMMEDIATE) or together (GROUPED).",
                requiredMode = Schema.RequiredMode.REQUIRED)
        GroupingMode groupingMode,
        @Schema(description = "Number of products that is enough for a grouped order.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        int groupMinItems,
        @Schema(description = "Price of the products that is enough for a grouped order, in euro.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        BigDecimal groupMinTotal,
        @Schema(description = "Minutes in which an automatic order can still be changed or cancelled before it is paid.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        int reviewWindowMinutes,
        @Schema(description = "Indicates whether paid orders are delivered immediately, for simulation.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        boolean instantDelivery,
        @Schema(description = "Last day without automatic orders. Format: YYYY-MM-DD.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date")
        LocalDate vacationUntil,
        @Schema(description = "Indicates whether there is active consent for automatic payments.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        boolean mandateActive,
        @Schema(description = "Timestamp when the consent was last given. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date-time")
        Instant mandateGivenAt,
        @Schema(description = "Payment method of the household.", requiredMode = Schema.RequiredMode.REQUIRED)
        PaymentType paymentType,
        @Schema(description = "Label of the card. Only present when the payment method is CARD.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String cardLabel,
        @Schema(description = "UUIDs of the merchants the household may order from.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Set<UUID> allowedMerchantIds,
        @Schema(description = "Product categories that may be ordered automatically.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Set<Category> allowedCategories,
        @Schema(description = "Allergens that must not be ordered automatically.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Set<Allergen> avoidedAllergens,
        @Schema(description = "All merchants, including the ones that are not allowed.",
                requiredMode = Schema.RequiredMode.REQUIRED)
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
