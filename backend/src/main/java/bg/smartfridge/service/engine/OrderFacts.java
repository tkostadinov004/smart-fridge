package bg.smartfridge.service.engine;

import bg.smartfridge.model.product.Allergen;
import bg.smartfridge.model.product.Category;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

public record OrderFacts(boolean automatic, Long merchantId, String merchantName, BigDecimal total, List<Line> lines,
                         BigDecimal spentToday, BigDecimal spentThisMonth, List<BigDecimal> previousTotals) {

    public record Line(String product, Category category, boolean ageRestricted, Set<Allergen> allergens, String unit,
                       BigDecimal unitPrice, BigDecimal maxUnitPrice, BigDecimal lastUnitPrice, int ordersLastDay) {
    }
}
