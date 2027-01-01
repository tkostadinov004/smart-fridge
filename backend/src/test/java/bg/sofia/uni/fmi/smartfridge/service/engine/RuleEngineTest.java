package bg.sofia.uni.fmi.smartfridge.service.engine;

import bg.sofia.uni.fmi.smartfridge.model.order.CheckCode;
import bg.sofia.uni.fmi.smartfridge.model.policy.AutonomyLevel;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.product.Allergen;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.assertj.core.api.Assertions.assertThat;

class RuleEngineTest {

    private final RuleEngine engine = new RuleEngine();
    private Policy policy;

    @BeforeEach
    void setUp() {
        policy = new Policy();
        policy.setAutonomyLevel(AutonomyLevel.AUTONOMOUS);
        policy.setMandateActive(true);
        policy.setOrderLimit(new BigDecimal("50"));
        policy.setDailyBudget(new BigDecimal("60"));
        policy.setMonthlyBudget(new BigDecimal("200"));
        policy.setMaxPriceIncreasePct(10);
        policy.getAllowedMerchantIds().add(uuid(1));
        policy.getAllowedCategories().addAll(Set.of(Category.DAIRY, Category.ALCOHOL));
    }

    @Test
    void anOrdinaryOrderPassesEverything() {
        assertThat(failed(order("20", "0", "0", milk("1.50", null, "1.50")))).isEmpty();
    }

    @Test
    void limitsAreInclusive() {
        assertThat(failed(order("50", "10", "150", milk("1.50", null, null)))).isEmpty();
        assertThat(failed(order("50.01", "10", "150", milk("1.50", null, null))))
                .containsExactly(CheckCode.ORDER_LIMIT, CheckCode.DAILY_BUDGET, CheckCode.MONTHLY_BUDGET);
    }

    @Test
    void priceCeilingAndPriceRise() {
        assertThat(failed(order("5", "0", "0", milk("1.65", "1.65", "1.50")))).isEmpty();
        assertThat(failed(order("5", "0", "0", milk("1.66", "1.65", "1.50"))))
                .containsExactly(CheckCode.MAX_PRICE, CheckCode.PRICE_RISE);
    }

    @Test
    void ageRestrictedProductsNeverGoAutomatically() {
        OrderFacts.Line beer = new OrderFacts.Line("Beer", Category.ALCOHOL, true, Set.of(), "l", BigDecimal.ONE, null,
                null, 0);
        assertThat(failed(order("5", "0", "0", beer))).containsExactly(CheckCode.AGE_RESTRICTED);
    }

    @Test
    void avoidedAllergens() {
        policy.getAvoidedAllergens().add(Allergen.MILK);
        assertThat(failed(order("5", "0", "0", milk("1.50", null, null)))).containsExactly(CheckCode.ALLERGEN);
    }

    @Test
    void withoutConsentOrWithUnknownMerchantOrCategory() {
        policy.setMandateActive(false);
        policy.getAllowedMerchantIds().clear();
        policy.getAllowedCategories().clear();
        assertThat(failed(order("5", "0", "0", milk("1.50", null, null))))
                .containsExactly(CheckCode.MANDATE, CheckCode.MERCHANT, CheckCode.CATEGORY);
    }

    @Test
    void unusualOrders() {
        OrderFacts.Line repeated = new OrderFacts.Line("Milk", Category.DAIRY, false, Set.of(), "l", BigDecimal.ONE,
                null, null, 2);
        assertThat(failed(order("5", "0", "0", repeated))).containsExactly(CheckCode.ANOMALY);

        OrderFacts large = new OrderFacts(true, uuid(1), "Shopper", new BigDecimal("31"), List.of(milk("1.50", null, null)),
                BigDecimal.ZERO, BigDecimal.ZERO, List.of(BigDecimal.TEN, BigDecimal.TEN, BigDecimal.TEN));
        assertThat(failed(large)).containsExactly(CheckCode.ANOMALY);
    }

    private List<CheckCode> failed(OrderFacts facts) {
        return engine.check(facts, policy).stream().filter(result -> !result.passed()).map(RuleEngine.Result::code)
                .toList();
    }

    private static OrderFacts order(String total, String today, String month, OrderFacts.Line line) {
        return new OrderFacts(true, uuid(1), "Shopper", new BigDecimal(total), List.of(line), new BigDecimal(today),
                new BigDecimal(month), List.of());
    }

    private static OrderFacts.Line milk(String price, String max, String last) {
        return new OrderFacts.Line("Milk", Category.DAIRY, false, Set.of(Allergen.MILK), "l", new BigDecimal(price),
                max == null ? null : new BigDecimal(max), last == null ? null : new BigDecimal(last), 0);
    }
}
