package bg.smartfridge.dto.output.fridge;

import bg.smartfridge.model.fridge.RefillMode;
import bg.smartfridge.model.fridge.StockRule;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Set;

/**
 * The automatic refill rule of a product.
 */
public record StockRuleDetailsDTO(
        BigDecimal minQuantity,
        RefillMode refillMode,
        BigDecimal refillAmount,
        BigDecimal maxUnitPrice,
        Set<String> brands,
        Instant snoozedUntil) {

    public static StockRuleDetailsDTO from(StockRule rule) {
        return rule == null ? null : new StockRuleDetailsDTO(rule.getMinQuantity(), rule.getRefillMode(),
                rule.getRefillAmount(), rule.getMaxUnitPrice(), Set.copyOf(rule.getBrands()), rule.getSnoozedUntil());
    }
}
