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

public record StockLevel(Product product, StockRule rule, List<FridgeItem> batches, BigDecimal quantity,
                         BigDecimal onOrder, BigDecimal dailyUse) {

    public boolean isLow() {
        return rule != null && rule.isAutomatic() && quantity.compareTo(rule.getMinQuantity()) <= 0;
    }

    public boolean isSnoozed(Instant now) {
        return rule != null && rule.getSnoozedUntil() != null && rule.getSnoozedUntil().isAfter(now);
    }

    public BigDecimal refillQuantity() {
        if (rule.getRefillMode() == RefillMode.FIXED) {
            return rule.getRefillAmount();
        }
        return rule.getRefillAmount().subtract(quantity).max(BigDecimal.ZERO);
    }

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

    public Integer daysLeft() {
        if (dailyUse.signum() == 0) {
            return null;
        }
        return quantity.divide(dailyUse, 0, RoundingMode.DOWN).intValue();
    }
}
