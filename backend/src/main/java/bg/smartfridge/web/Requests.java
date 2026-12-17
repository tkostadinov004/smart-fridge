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

/** Заявките към API-то с правилата за валидност. Съобщенията се показват директно на потребителя. */
public final class Requests {

    private static final String QUANTITY_MESSAGE = "Въведете количество между 0,001 и 1000.";
    private static final String MONEY_MESSAGE = "Въведете сума между 0 и 10 000 €.";

    private Requests() {
    }

    /** С inviteCode потребителят се присъединява към съществуващо домакинство, без него създава ново. */
    public record Register(
            @NotBlank(message = "Въведете име.") @Size(max = 80) String name,
            @NotBlank(message = "Въведете имейл.") @Size(max = 200)
            @Pattern(regexp = "[^@\\s]+@[^@\\s]+\\.[^@\\s]+", message = "Имейлът не изглежда валиден.") String email,
            @NotNull(message = "Въведете парола.") @Size(min = 8, max = 72, message = "Паролата трябва да е поне 8 знака.") String password,
            @Size(max = 120) String householdName,
            @Size(max = 300) String address,
            @Size(max = 12) String inviteCode,
            boolean sampleData) {
    }

    public record Login(@NotBlank(message = "Въведете имейл.") String email,
                        @NotBlank(message = "Въведете парола.") String password) {
    }

    public record UpdateHousehold(@NotBlank(message = "Въведете име.") @Size(max = 120) String name,
                                  @NotBlank(message = "Въведете адрес.") @Size(max = 300) String address,
                                  @NotBlank(message = "Потвърдете с паролата си.") String password) {
    }

    public record NewProduct(@NotBlank(message = "Въведете име на продукта.") @Size(max = 120) String name,
                             @NotNull(message = "Изберете категория.") Category category,
                             @NotNull @Pattern(regexp = "л|кг|бр\\.", message = "Изберете мярка.") String unit,
                             @Min(1) @Max(3650) int shelfLifeDays,
                             @Size(max = 20) String barcode) {
    }

    public record AddToFridge(@NotNull(message = "Изберете продукт.") Long productId,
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

    public record SaveRule(@NotNull(message = "Въведете минимум.") @DecimalMin(value = "0", message = QUANTITY_MESSAGE)
                           @DecimalMax(value = "1000", message = QUANTITY_MESSAGE) BigDecimal minQuantity,
                           @NotNull RefillMode refillMode,
                           @NotNull(message = "Въведете количество за зареждане.")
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
                             @NotBlank(message = "Потвърдете с паролата си.") String password) {
    }

    /** @param cardId идентификатор на тестова карта; нужен е само при плащане с карта */
    public record ChangePayment(@NotNull(message = "Изберете начин на плащане.") PaymentType type,
                                String cardId,
                                @NotBlank(message = "Потвърдете с паролата си.") String password) {
    }

    public record GiveMandate(@NotBlank(message = "Потвърдете с паролата си.") String password) {
    }

    public record Vacation(LocalDate until) {
    }

    /** @param requestId създава се от клиента веднъж за всяко намерение и пази от двойно зареждане */
    public record TopUp(@NotNull(message = "Въведете сума.") @DecimalMin(value = "1", message = "Най-малката сума е 1 €.")
                        @DecimalMax(value = "1000", message = "Най-голямата сума е 1000 €.")
                        @Digits(integer = 4, fraction = 2, message = "Сумата може да има до 2 знака след запетаята.") BigDecimal amount,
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
                         @NotBlank(message = "Опишете причината.") @Size(max = 200) String reason,
                         @NotBlank @Size(max = 60) String requestId) {
    }

    public record OrderNow(@DecimalMin(value = "1", message = "Сумата за пазара трябва да е поне 1 €.")
                           @DecimalMax(value = "10000", message = MONEY_MESSAGE) BigDecimal maxTotal) {
    }

    public record AddToList(@NotNull(message = "Изберете продукт.") Long productId,
                            @NotNull(message = QUANTITY_MESSAGE) @DecimalMin(value = "0.001", message = QUANTITY_MESSAGE)
                            @DecimalMax(value = "1000", message = QUANTITY_MESSAGE) BigDecimal quantity,
                            @Size(max = 200) String note) {
    }

    public record Ingredient(@NotNull(message = "Изберете продукт за всяка съставка.") Long productId,
                             @NotNull(message = QUANTITY_MESSAGE) @DecimalMin(value = "0.001", message = QUANTITY_MESSAGE)
                             @DecimalMax(value = "1000", message = QUANTITY_MESSAGE) BigDecimal quantity) {
    }

    public record SaveRecipe(@NotBlank(message = "Въведете име на рецептата.") @Size(max = 120) String name,
                             @Size(max = 4000) String instructions,
                             @NotNull @Valid @Size(min = 1, message = "Добавете поне една съставка.") List<Ingredient> ingredients) {
    }

    /** Попълва се или recipeId, или productId с количество. */
    public record Plan(Long recipeId, Long productId,
                       @DecimalMin(value = "0.001", message = QUANTITY_MESSAGE)
                       @DecimalMax(value = "1000", message = QUANTITY_MESSAGE) BigDecimal quantity,
                       @NotNull(message = "Изберете дата.") LocalDate plannedFor) {
    }
}
