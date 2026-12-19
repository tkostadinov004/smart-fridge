package bg.sofia.uni.fmi.smartfridge.service.engine;

import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * The stock of a product in a household.
 *
 * @param product  the product
 * @param rule     the refill rule of the product, or {@code null}
 * @param batches  the batches in the fridge, sorted by expiry date
 * @param quantity the total quantity in the fridge
 * @param onOrder  the quantity in open orders
 * @param dailyUse the average quantity used per day
 */
public record StockLevel(Product product, StockRule rule, List<FridgeItem> batches, BigDecimal quantity,
                         BigDecimal onOrder, BigDecimal dailyUse) {

    /**
     * Checks whether the product should be ordered automatically.
     *
     * @return {@code true} if the product has an automatic refill rule and the quantity is at or below its minimum,
     * {@code false} otherwise
     */
    public boolean isLow() {
        return rule != null && rule.isAutomatic() && quantity.compareTo(rule.getMinQuantity()) <= 0;
    }

    /**
     * Checks whether automatic orders of the product are paused.
     *
     * @param now the current time
     * @return {@code true} if the refill rule is snoozed after {@code now}, {@code false} otherwise
     */
    public boolean isSnoozed(Instant now) {
        return rule != null && rule.getSnoozedUntil() != null && rule.getSnoozedUntil().isAfter(now);
    }

    /**
     * Returns how much to order. Must only be called when the product has a refill rule.
     *
     * @return the refill amount for {@link RefillMode#FIXED}, otherwise what is missing up to the refill amount
     */
    public BigDecimal refillQuantity() {
        if (rule.getRefillMode() == RefillMode.FIXED) {
            return rule.getRefillAmount();
        }
        return rule.getRefillAmount().subtract(quantity).max(BigDecimal.ZERO);
    }

    /**
     * Returns the quantity at which the product counts as full, for showing how full it is.
     *
     * @return the quantity after a refill, at least the current quantity, or the current quantity but at least 1 if
     * the product has no refill rule
     */
    public BigDecimal fullQuantity() {
        BigDecimal full = BigDecimal.ONE;
        if (rule != null) {
            full = rule.getRefillMode() == RefillMode.FIXED
                    ? rule.getMinQuantity().add(rule.getRefillAmount())
                    : rule.getRefillAmount();
        }
        return full.max(quantity);
    }

    /**
     * Returns the earliest expiry date of the batches.
     *
     * @return the earliest expiry date, or {@code null} if no batch has one
     */
    public LocalDate nearestExpiry() {
        return batches.stream().map(FridgeItem::getExpiresOn).filter(Objects::nonNull)
                .min(LocalDate::compareTo).orElse(null);
    }

    /**
     * Returns for how many whole days the quantity lasts at the current daily use.
     *
     * @return the number of days, or {@code null} if the product is not used
     */
    public Integer daysLeft() {
        if (dailyUse.signum() == 0) {
            return null;
        }
        return quantity.divide(dailyUse, 0, RoundingMode.DOWN).intValue();
    }
}
