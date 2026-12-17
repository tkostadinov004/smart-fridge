package bg.smartfridge.web;

import bg.smartfridge.domain.Allergen;
import bg.smartfridge.domain.AutonomyLevel;
import bg.smartfridge.domain.Category;
import bg.smartfridge.domain.CheckCode;
import bg.smartfridge.domain.EventType;
import bg.smartfridge.domain.GroupingMode;
import bg.smartfridge.domain.NotificationType;
import bg.smartfridge.domain.OrderOrigin;
import bg.smartfridge.domain.OrderStatus;
import bg.smartfridge.domain.PaymentOperation;
import bg.smartfridge.domain.PaymentType;
import bg.smartfridge.domain.RefillMode;
import bg.smartfridge.domain.Role;
import bg.smartfridge.domain.ShoppingStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Отговорите на API-то. Съответстват на типовете във frontend/src/api/types.ts. */
public final class Views {

    private Views() {
    }

    public record Session(String token, Me me) {
    }

    public record Me(Long id, String name, String email, Role role, String householdName, String address) {
    }

    public record Member(Long id, String name, String email, Role role) {
    }

    public record HouseholdView(String name, String address, String inviteCode, List<Member> members) {
    }

    public record ProductView(Long id, String name, Category category, String unit, String barcode, String vessel,
                              boolean ageRestricted, Set<Allergen> allergens, int shelfLifeDays, List<String> brands) {
    }

    public record Batch(Long id, String brand, BigDecimal quantity, Instant addedAt, LocalDate expiresOn) {
    }

    public record RuleView(BigDecimal minQuantity, RefillMode refillMode, BigDecimal refillAmount,
                           BigDecimal maxUnitPrice, Set<String> brands, Instant snoozedUntil) {
    }

    public record StockView(Long productId, String name, Category category, String unit, String vessel,
                            BigDecimal quantity, BigDecimal fullQuantity, BigDecimal onOrder, boolean low,
                            LocalDate nearestExpiry, Integer daysLeft, RuleView rule, List<Batch> batches) {
    }

    /** @param newOrderIds поръчки, които промяната е задействала */
    public record FridgeChange(List<Long> newOrderIds) {
    }

    public record EventView(Long id, String product, String unit, EventType type, BigDecimal quantity, String actor,
                            String note, Instant at) {
    }

    public record CheckView(CheckCode code, boolean passed, String message) {
    }

    public record LineView(Long id, Long productId, String product, String unit, String brand, BigDecimal packSize,
                           BigDecimal packPrice, int packs, Integer deliveredPacks, int refundedPacks, String reason) {
    }

    public record PaymentView(Long id, Long orderId, PaymentOperation operation, PaymentType method, BigDecimal amount,
                              boolean succeeded, String message, Instant at) {
    }

    public record OrderSummary(Long id, OrderStatus status, OrderOrigin origin, String merchant, String triggerNote,
                               BigDecimal total, BigDecimal chargedTotal, BigDecimal refundedTotal,
                               PaymentType paymentType, Instant createdAt, Instant reviewUntil, Instant deliveredAt) {
    }

    public record OrderView(OrderSummary summary, String decisionNote, String failureNote, int paymentAttempts,
                            String approvedBy, String receiptNumber, BigDecimal subtotal, BigDecimal deliveryFee,
                            int deliveryHours, Instant placedAt, Instant shippedAt, Instant closedAt,
                            List<LineView> lines, List<CheckView> checks, List<PaymentView> payments) {
    }

    public record LowItem(Long productId, String product, String unit, BigDecimal quantity, BigDecimal onOrder,
                          Instant snoozedUntil) {
    }

    public record ShoppingView(Long id, Long productId, String product, String unit, BigDecimal quantity,
                               ShoppingStatus status, String addedBy, String note, Long orderId) {
    }

    public record QuoteView(Long merchantId, String merchant, int found, List<String> missing, BigDecimal subtotal,
                            BigDecimal fee, BigDecimal total, int deliveryHours, BigDecimal minOrder,
                            boolean belowMinimum) {
    }

    public record ShoppingList(List<LowItem> low, List<ShoppingView> items, List<QuoteView> quotes) {
    }

    public record IngredientView(Long productId, String product, String unit, BigDecimal quantity, BigDecimal available) {
    }

    public record RecipeView(Long id, String name, String instructions, List<IngredientView> ingredients, boolean ready) {
    }

    public record PlanView(Long id, Long recipeId, Long productId, String title, BigDecimal quantity, String unit,
                           LocalDate plannedFor, String createdBy) {
    }

    public record MerchantView(Long id, String name, BigDecimal deliveryFee, BigDecimal freeDeliveryFrom,
                               BigDecimal minOrder, int deliveryHours) {
    }

    public record PolicyView(AutonomyLevel autonomyLevel, BigDecimal semiAutoLimit, BigDecimal orderLimit,
                             BigDecimal dailyBudget, BigDecimal monthlyBudget, int maxPriceIncreasePct,
                             GroupingMode groupingMode, int groupMinItems, BigDecimal groupMinTotal,
                             int reviewWindowMinutes, boolean instantDelivery, LocalDate vacationUntil,
                             boolean mandateActive, Instant mandateGivenAt, PaymentType paymentType, String cardLabel,
                             Set<Long> allowedMerchantIds, Set<Category> allowedCategories,
                             Set<Allergen> avoidedAllergens, List<MerchantView> merchants) {
    }

    public record WalletView(BigDecimal balance, BigDecimal held, BigDecimal available) {
    }

    public record CategorySpend(String category, BigDecimal amount) {
    }

    public record MonthSpend(String month, BigDecimal amount) {
    }

    public record MoneyView(WalletView wallet, BigDecimal spentToday, BigDecimal dailyBudget, BigDecimal spentThisMonth,
                            BigDecimal monthlyBudget, List<CategorySpend> byCategory, List<MonthSpend> byMonth,
                            List<PaymentView> payments) {
    }

    public record NotificationView(Long id, NotificationType type, String title, String body, Long orderId,
                                   Instant createdAt, boolean read) {
    }

    public record AuditView(Long id, String actor, String action, String detail, Long orderId, Instant at) {
    }
}
