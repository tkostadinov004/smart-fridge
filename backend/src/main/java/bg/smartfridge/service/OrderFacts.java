package bg.smartfridge.service;

import bg.smartfridge.domain.Allergen;
import bg.smartfridge.domain.Category;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

/** Всичко, което двигателят за правила трябва да знае за една поръчка. */
public record OrderFacts(boolean automatic, Long merchantId, String merchantName, BigDecimal total, List<Line> lines,
                         BigDecimal spentToday, BigDecimal spentThisMonth, List<BigDecimal> previousTotals) {

    /**
     * @param maxUnitPrice   таванът от правилото за продукта или null
     * @param lastUnitPrice  единичната цена при последната покупка или null
     * @param ordersLastDay  в колко други поръчки е купен продуктът през последните 24 часа
     */
    public record Line(String product, Category category, boolean ageRestricted, Set<Allergen> allergens, String unit,
                       BigDecimal unitPrice, BigDecimal maxUnitPrice, BigDecimal lastUnitPrice, int ordersLastDay) {
    }
}
