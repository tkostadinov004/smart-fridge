package bg.smartfridge.service;

import bg.smartfridge.domain.FridgeItem;
import bg.smartfridge.domain.Product;
import bg.smartfridge.domain.RefillMode;
import bg.smartfridge.domain.StockRule;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * Състоянието на един продукт: колко има, колко пътува и какво е правилото за него.
 *
 * @param rule     правилото за зареждане или null
 * @param onOrder  количество в отворени поръчки
 * @param dailyUse средна дневна консумация за последните 28 дни
 */
public record StockLevel(Product product, StockRule rule, List<FridgeItem> batches, BigDecimal quantity,
                         BigDecimal onOrder, BigDecimal dailyUse) {

    /** Под или на минимума. Минимум 0 значи, че продуктът не се следи. */
    public boolean isLow() {
        return rule != null && rule.isAutomatic() && quantity.compareTo(rule.getMinQuantity()) <= 0;
    }

    public boolean isSnoozed(Instant now) {
        return rule != null && rule.getSnoozedUntil() != null && rule.getSnoozedUntil().isAfter(now);
    }

    /** Колко да се поръча, когато продуктът е на минимума. */
    public BigDecimal refillQuantity() {
        if (rule.getRefillMode() == RefillMode.FIXED) {
            return rule.getRefillAmount();
        }
        return rule.getRefillAmount().subtract(quantity).max(BigDecimal.ZERO);
    }

    /** Количеството, което приемаме за „пълно“ (за показване). */
    public BigDecimal fullQuantity() {
        BigDecimal full = BigDecimal.ONE;
        if (rule != null) {
            full = rule.getRefillMode() == RefillMode.FIXED
                    ? rule.getMinQuantity().add(rule.getRefillAmount())
                    : rule.getRefillAmount();
        }
        return full.max(quantity);
    }

    public LocalDate nearestExpiry() {
        return batches.stream().map(FridgeItem::getExpiresOn).filter(Objects::nonNull)
                .min(LocalDate::compareTo).orElse(null);
    }

    /** За колко дни ще стигне при досегашната консумация, или null без достатъчно данни. */
    public Integer daysLeft() {
        if (dailyUse.signum() == 0) {
            return null;
        }
        return quantity.divide(dailyUse, 0, RoundingMode.DOWN).intValue();
    }
}
