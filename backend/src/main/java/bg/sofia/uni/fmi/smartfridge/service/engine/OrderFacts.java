package bg.sofia.uni.fmi.smartfridge.service.engine;

import bg.sofia.uni.fmi.smartfridge.model.product.Allergen;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

public record OrderFacts(boolean automatic, Long merchantId, String merchantName, BigDecimal total, List<Line> lines,
                         BigDecimal spentToday, BigDecimal spentThisMonth, List<BigDecimal> previousTotals) {

    public record Line(String product, Category category, boolean ageRestricted, Set<Allergen> allergens, String unit,
                       BigDecimal unitPrice, BigDecimal maxUnitPrice, BigDecimal lastUnitPrice, int ordersLastDay) {
    }
}
