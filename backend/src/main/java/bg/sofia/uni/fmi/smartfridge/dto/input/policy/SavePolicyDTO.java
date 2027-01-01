package bg.sofia.uni.fmi.smartfridge.dto.input.policy;

import bg.sofia.uni.fmi.smartfridge.model.policy.AutonomyLevel;
import bg.sofia.uni.fmi.smartfridge.model.policy.GroupingMode;
import bg.sofia.uni.fmi.smartfridge.model.product.Allergen;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.Set;
import java.util.UUID;

/**
 * Request body for the household's spending and autonomy rules.
 */
@Schema(description = "Request body for the household's spending and autonomy rules.")
public record SavePolicyDTO(
        @NotNull
        @Schema(description = "How much the system may do on its own: MANUAL (every order waits for approval), SEMI_AUTO (orders up to semiAutoLimit proceed on their own) or AUTONOMOUS (every order that satisfies the rules proceeds on its own).",
                requiredMode = Schema.RequiredMode.REQUIRED)
        AutonomyLevel autonomyLevel,
        @NotNull(message = ValidationConstants.MONEY_RANGE) @DecimalMin(value = "0", message = ValidationConstants.MONEY_RANGE) @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE)
        @Schema(description = "Highest order total that proceeds without approval at level SEMI_AUTO, in euro. Must be between 0 and 10000.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal semiAutoLimit,
        @NotNull(message = ValidationConstants.MONEY_RANGE) @DecimalMin(value = "0", message = ValidationConstants.MONEY_RANGE) @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE)
        @Schema(description = "Highest total of an automatic order, in euro. Must be between 0 and 10000.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal orderLimit,
        @NotNull(message = ValidationConstants.MONEY_RANGE) @DecimalMin(value = "0", message = ValidationConstants.MONEY_RANGE) @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE)
        @Schema(description = "Budget for one day, in euro. Must be between 0 and 10000.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal dailyBudget,
        @NotNull(message = ValidationConstants.MONEY_RANGE) @DecimalMin(value = "0", message = ValidationConstants.MONEY_RANGE) @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE)
        @Schema(description = "Budget for one calendar month, in euro. Must be between 0 and 10000.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal monthlyBudget,
        @Min(0) @Max(1000)
        @Schema(description = "Highest allowed price increase compared to the last purchase, in percent. Must be between 0 and 1000.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        int maxPriceIncreasePct,
        @NotNull
        @Schema(description = "Whether low products are ordered right away (IMMEDIATE) or together (GROUPED).",
                requiredMode = Schema.RequiredMode.REQUIRED)
        GroupingMode groupingMode,
        @Min(1) @Max(50)
        @Schema(description = "Number of products that is enough for a grouped order. Must be between 1 and 50.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        int groupMinItems,
        @DecimalMin(value = "0", message = ValidationConstants.MONEY_RANGE) @DecimalMax(value = "10000", message = ValidationConstants.MONEY_RANGE)
        @Schema(description = "Price of the products that is enough for a grouped order, in euro. Optional. Must be between 0 and 10000.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        BigDecimal groupMinTotal,
        @Min(0) @Max(10080)
        @Schema(description = "Minutes in which an automatic order can still be changed or cancelled before it is paid. Must be between 0 and 10080.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        int reviewWindowMinutes,
        @Schema(description = "Whether paid orders are delivered immediately, for simulation. Defaults to false.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        boolean instantDelivery,
        @NotNull
        @Schema(description = "UUIDs of the merchants the household may order from.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Set<UUID> allowedMerchantIds,
        @NotNull
        @Schema(description = "Product categories that may be ordered automatically.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Set<Category> allowedCategories,
        @NotNull
        @Schema(description = "Allergens that must not be ordered automatically.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Set<Allergen> avoidedAllergens,
        @NotBlank(message = ValidationConstants.CONFIRM_PASSWORD)
        @Schema(description = "Password of the logged-in user, as confirmation. Must not be blank.",
                requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1)
        String password) {
}
