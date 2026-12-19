package bg.sofia.uni.fmi.smartfridge.dto.input.policy;

import bg.sofia.uni.fmi.smartfridge.model.policy.AutonomyLevel;
import bg.sofia.uni.fmi.smartfridge.model.policy.GroupingMode;
import bg.sofia.uni.fmi.smartfridge.model.product.Allergen;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Request body for the household's spending and autonomy rules.
 */
public record SavePolicyDTO(
        @NotNull AutonomyLevel autonomyLevel,
        @NotNull(message = ValidationConstants.MONEY_RANGE) @DecimalMin(value = "0", message = ValidationConstants.MONEY_RANGE) @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE) BigDecimal semiAutoLimit,
        @NotNull(message = ValidationConstants.MONEY_RANGE) @DecimalMin(value = "0", message = ValidationConstants.MONEY_RANGE) @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE) BigDecimal orderLimit,
        @NotNull(message = ValidationConstants.MONEY_RANGE) @DecimalMin(value = "0", message = ValidationConstants.MONEY_RANGE) @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE) BigDecimal dailyBudget,
        @NotNull(message = ValidationConstants.MONEY_RANGE) @DecimalMin(value = "0", message = ValidationConstants.MONEY_RANGE) @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE) BigDecimal monthlyBudget,
        @Min(0) @Max(1000) int maxPriceIncreasePct,
        @NotNull GroupingMode groupingMode,
        @Min(1) @Max(50) int groupMinItems,
        @DecimalMin(value = "0", message = ValidationConstants.MONEY_RANGE) @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE) BigDecimal groupMinTotal,
        @Min(0) @Max(10080) int reviewWindowMinutes,
        boolean instantDelivery,
        @NotNull Set<Long> allowedMerchantIds,
        @NotNull Set<Category> allowedCategories,
        @NotNull Set<Allergen> avoidedAllergens,
        @NotBlank(message = ValidationConstants.CONFIRM_PASSWORD) String password) {
}
