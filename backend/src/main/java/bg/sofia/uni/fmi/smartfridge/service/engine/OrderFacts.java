package bg.sofia.uni.fmi.smartfridge.service.engine;

import bg.sofia.uni.fmi.smartfridge.model.product.Allergen;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * The facts about an order that the {@link RuleEngine} checks.
 *
 * @param automatic      whether the system created the order on its own
 * @param merchantId     the id of the merchant
 * @param merchantName   the name of the merchant
 * @param total          the total of the order, including delivery
 * @param lines          the lines of the order
 * @param spentToday     the amount spent and held today, without this order
 * @param spentThisMonth the amount spent and held this month, without this order
 * @param previousTotals the totals of the latest placed orders
 */
public record OrderFacts(boolean automatic, UUID merchantId, String merchantName, BigDecimal total, List<Line> lines,
                         BigDecimal spentToday, BigDecimal spentThisMonth, List<BigDecimal> previousTotals) {

    /**
     * The facts about one line of an order.
     *
     * @param product       the name of the product
     * @param category      the category of the product
     * @param ageRestricted whether the product is age-restricted
     * @param allergens     the allergens of the product
     * @param unit          the unit of the product
     * @param unitPrice     the price per unit
     * @param maxUnitPrice  the price cap per unit from the refill rule, or {@code null}
     * @param lastUnitPrice the price per unit in the last placed order, or {@code null}
     * @param ordersLastDay in how many orders of the last 24 hours the product was
     */
    public record Line(String product, Category category, boolean ageRestricted, Set<Allergen> allergens, String unit,
                       BigDecimal unitPrice, BigDecimal maxUnitPrice, BigDecimal lastUnitPrice, int ordersLastDay) {
    }
}
