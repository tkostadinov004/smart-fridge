package bg.sofia.uni.fmi.smartfridge.dto.output.fridge;

import bg.sofia.uni.fmi.smartfridge.model.product.Category;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * How much of a product is in the fridge and how it is replenished.
 */
public record StockDetailsDTO(
        Long productId,
        String name,
        Category category,
        String unit,
        String vessel,
        BigDecimal quantity,
        BigDecimal fullQuantity,
        BigDecimal onOrder,
        boolean low,
        LocalDate nearestExpiry,
        Integer daysLeft,
        StockRuleDetailsDTO rule,
        List<BatchDTO> batches) {
}
