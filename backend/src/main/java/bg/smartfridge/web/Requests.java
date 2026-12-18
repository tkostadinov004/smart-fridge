package bg.smartfridge.web;

import bg.smartfridge.domain.Allergen;
import bg.smartfridge.domain.AutonomyLevel;
import bg.smartfridge.domain.Category;
import bg.smartfridge.domain.GroupingMode;
import bg.smartfridge.domain.PaymentType;
import bg.smartfridge.domain.RefillMode;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public final class Requests {

    private static final String QUANTITY_MESSAGE = "Enter a quantity between 0.001 and 1000.";
    private static final String MONEY_MESSAGE = "Enter an amount between 0 and 10,000 €.";

    private Requests() {
    }

    public record Register(
            @NotBlank(message = "Enter a name.") @Size(max = 80) String name,
            @NotBlank(message = "Enter an email.") @Size(max = 200)
            @Pattern(regexp = "[^@\\s]+@[^@\\s]+\\.[^@\\s]+", message = "The email does not look valid.") String email,
            @NotNull(message = "Enter a password.") @Size(min = 8, max = 72, message = "The password must be at least 8 characters long.") String password,
            @Size(max = 120) String householdName,
            @Size(max = 300) String address,
            @Size(max = 12) String inviteCode,
            boolean sampleData) {
    }

    public record Login(@NotBlank(message = "Enter an email.") String email,
                        @NotBlank(message = "Enter a password.") String password) {
    }

    public record UpdateHousehold(@NotBlank(message = "Enter a name.") @Size(max = 120) String name,
                                  @NotBlank(message = "Enter an address.") @Size(max = 300) String address,
                                  @NotBlank(message = "Confirm with your password.") String password) {
    }

    public record NewProduct(@NotBlank(message = "Enter the product name.") @Size(max = 120) String name,
                             @NotNull(message = "Choose a category.") Category category,
                             @NotNull @Pattern(regexp = "l|kg|pcs", message = "Choose a unit.") String unit,
                             @Min(1) @Max(3650) int shelfLifeDays,
                             @Size(max = 20) String barcode) {
    }

    public record AddToFridge(@NotNull(message = "Choose a product.") Long productId,
                              @NotNull(message = QUANTITY_MESSAGE) @DecimalMin(value = "0.001", message = QUANTITY_MESSAGE)
                              @DecimalMax(value = "1000", message = QUANTITY_MESSAGE) BigDecimal quantity,
                              @Size(max = 80) String brand,
                              LocalDate expiresOn) {
    }

    public record Consume(@NotNull Long productId,
                          @NotNull(message = QUANTITY_MESSAGE) @DecimalMin(value = "0.001", message = QUANTITY_MESSAGE)
                          @DecimalMax(value = "1000", message = QUANTITY_MESSAGE) BigDecimal quantity,
                          boolean thrownAway,
                          @Size(max = 200) String note) {
    }

    public record CorrectBatch(@NotNull(message = QUANTITY_MESSAGE) @DecimalMin(value = "0", message = QUANTITY_MESSAGE)
                               @DecimalMax(value = "1000", message = QUANTITY_MESSAGE) BigDecimal quantity,
                               LocalDate expiresOn) {
    }

    public record SaveRule(@NotNull(message = "Enter a minimum.") @DecimalMin(value = "0", message = QUANTITY_MESSAGE)
                           @DecimalMax(value = "1000", message = QUANTITY_MESSAGE) BigDecimal minQuantity,
                           @NotNull RefillMode refillMode,
                           @NotNull(message = "Enter a refill quantity.")
                           @DecimalMin(value = "0", message = QUANTITY_MESSAGE)
                           @DecimalMax(value = "1000", message = QUANTITY_MESSAGE) BigDecimal refillAmount,
                           @DecimalMin(value = "0.01", message = MONEY_MESSAGE) @DecimalMax(value = "10000", message = MONEY_MESSAGE)
                           BigDecimal maxUnitPrice,
                           @NotNull Set<String> brands) {
    }

    public record SavePolicy(@NotNull AutonomyLevel autonomyLevel,
                             @NotNull(message = MONEY_MESSAGE) @DecimalMin(value = "0", message = MONEY_MESSAGE) @DecimalMax(value = "10000", message = MONEY_MESSAGE) BigDecimal semiAutoLimit,
                             @NotNull(message = MONEY_MESSAGE) @DecimalMin(value = "0", message = MONEY_MESSAGE) @DecimalMax(value = "10000", message = MONEY_MESSAGE) BigDecimal orderLimit,
                             @NotNull(message = MONEY_MESSAGE) @DecimalMin(value = "0", message = MONEY_MESSAGE) @DecimalMax(value = "10000", message = MONEY_MESSAGE) BigDecimal dailyBudget,
                             @NotNull(message = MONEY_MESSAGE) @DecimalMin(value = "0", message = MONEY_MESSAGE) @DecimalMax(value = "10000", message = MONEY_MESSAGE) BigDecimal monthlyBudget,
                             @Min(0) @Max(1000) int maxPriceIncreasePct,
                             @NotNull GroupingMode groupingMode,
                             @Min(1) @Max(50) int groupMinItems,
                             @DecimalMin(value = "0", message = MONEY_MESSAGE) @DecimalMax(value = "10000", message = MONEY_MESSAGE) BigDecimal groupMinTotal,
                             @Min(0) @Max(10080) int reviewWindowMinutes,
                             boolean instantDelivery,
                             @NotNull Set<Long> allowedMerchantIds,
                             @NotNull Set<Category> allowedCategories,
                             @NotNull Set<Allergen> avoidedAllergens,
                             @NotBlank(message = "Confirm with your password.") String password) {
    }

    public record ChangePayment(@NotNull(message = "Choose a payment method.") PaymentType type,
                                String cardId,
                                @NotBlank(message = "Confirm with your password.") String password) {
    }

    public record GiveMandate(@NotBlank(message = "Confirm with your password.") String password) {
    }

    public record Vacation(LocalDate until) {
    }

    public record TopUp(@NotNull(message = "Enter an amount.") @DecimalMin(value = "1", message = "The minimum amount is 1 €.")
                        @DecimalMax(value = "1000", message = "The maximum amount is 1000 €.")
                        @Digits(integer = 4, fraction = 2, message = "The amount can have at most 2 decimal places.") BigDecimal amount,
                        @NotBlank @Size(max = 60) String requestId) {
    }

    public record LinePacks(@NotNull Long lineId, @Min(0) @Max(1000) int packs) {
    }

    public record EditOrder(@NotNull @Valid List<LinePacks> lines) {
    }

    public record CancelOrder(@Min(0) @Max(365) int snoozeDays) {
    }

    public record Deliver(@NotNull @Valid List<LinePacks> lines) {
    }

    public record Refund(@NotNull @Valid List<LinePacks> lines,
                         @NotBlank(message = "Describe the reason.") @Size(max = 200) String reason,
                         @NotBlank @Size(max = 60) String requestId) {
    }

    public record OrderNow(@DecimalMin(value = "1", message = "The shopping amount must be at least 1 €.")
                           @DecimalMax(value = "10000", message = MONEY_MESSAGE) BigDecimal maxTotal) {
    }

    public record AddToList(@NotNull(message = "Choose a product.") Long productId,
                            @NotNull(message = QUANTITY_MESSAGE) @DecimalMin(value = "0.001", message = QUANTITY_MESSAGE)
                            @DecimalMax(value = "1000", message = QUANTITY_MESSAGE) BigDecimal quantity,
                            @Size(max = 200) String note) {
    }

    public record Ingredient(@NotNull(message = "Choose a product for each ingredient.") Long productId,
                             @NotNull(message = QUANTITY_MESSAGE) @DecimalMin(value = "0.001", message = QUANTITY_MESSAGE)
                             @DecimalMax(value = "1000", message = QUANTITY_MESSAGE) BigDecimal quantity) {
    }

    public record SaveRecipe(@NotBlank(message = "Enter the recipe name.") @Size(max = 120) String name,
                             @Size(max = 4000) String instructions,
                             @NotNull @Valid @Size(min = 1, message = "Add at least one ingredient.") List<Ingredient> ingredients) {
    }

    public record Plan(Long recipeId, Long productId,
                       @DecimalMin(value = "0.001", message = QUANTITY_MESSAGE)
                       @DecimalMax(value = "1000", message = QUANTITY_MESSAGE) BigDecimal quantity,
                       @NotNull(message = "Choose a date.") LocalDate plannedFor) {
    }
}
