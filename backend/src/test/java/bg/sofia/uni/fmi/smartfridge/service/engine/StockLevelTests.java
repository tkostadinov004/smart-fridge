package bg.sofia.uni.fmi.smartfridge.service.engine;

import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.TODAY;
import static bg.sofia.uni.fmi.smartfridge.TestData.fridgeItem;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.stockRule;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class StockLevelTests {
    private static final Product MILK = milk();

    @Test
    void testIsLow_FalseWithoutRule() {
        assertFalse(level(null, "0").isLow());
    }

    @Test
    void testIsLow_FalseWhenRuleIsNotAutomatic() {
        assertFalse(level(stockRule(MILK, "0", RefillMode.UP_TO, "2"), "0").isLow());
    }

    @Test
    void testIsLow_TrueAtTheMinimum() {
        assertTrue(level(stockRule(MILK, "1", RefillMode.UP_TO, "3"), "1").isLow());
    }

    @Test
    void testIsLow_FalseAboveTheMinimum() {
        assertFalse(level(stockRule(MILK, "1", RefillMode.UP_TO, "3"), "1.5").isLow());
    }

    @Test
    void testIsSnoozed_FalseWithoutRuleOrSnooze() {
        assertFalse(level(null, "1").isSnoozed(NOW));
        assertFalse(level(stockRule(MILK, "1", RefillMode.UP_TO, "3"), "1").isSnoozed(NOW));
    }

    @Test
    void testIsSnoozed_TrueOnlyBeforeSnoozeEnds() {
        StockRule rule = stockRule(MILK, "1", RefillMode.UP_TO, "3");
        rule.setSnoozedUntil(NOW.plus(Duration.ofHours(1)));
        StockLevel level = level(rule, "1");

        assertTrue(level.isSnoozed(NOW));
        assertFalse(level.isSnoozed(NOW.plus(Duration.ofHours(2))));
    }

    @Test
    void testRefillQuantity_FixedReturnsRefillAmount() {
        StockLevel level = level(stockRule(MILK, "1", RefillMode.FIXED, "2"), "0.5");

        assertThat(level.refillQuantity()).isEqualByComparingTo("2");
    }

    @Test
    void testRefillQuantity_UpToReturnsWhatIsMissing() {
        StockLevel level = level(stockRule(MILK, "1", RefillMode.UP_TO, "3"), "0.5");

        assertThat(level.refillQuantity()).isEqualByComparingTo("2.5");
    }

    @Test
    void testRefillQuantity_UpToIsNeverNegative() {
        StockLevel level = level(stockRule(MILK, "1", RefillMode.UP_TO, "3"), "4");

        assertThat(level.refillQuantity()).isEqualByComparingTo("0");
    }

    @Test
    void testFullQuantity_WithoutRuleIsAtLeastOne() {
        assertThat(level(null, "0.5").fullQuantity()).isEqualByComparingTo("1");
        assertThat(level(null, "3").fullQuantity()).isEqualByComparingTo("3");
    }

    @Test
    void testFullQuantity_FixedIsMinimumPlusRefillAmount() {
        assertThat(level(stockRule(MILK, "1", RefillMode.FIXED, "2"), "0").fullQuantity()).isEqualByComparingTo("3");
    }

    @Test
    void testFullQuantity_UpToIsTargetButAtLeastCurrentQuantity() {
        StockRule rule = stockRule(MILK, "1", RefillMode.UP_TO, "4");

        assertThat(level(rule, "2").fullQuantity()).isEqualByComparingTo("4");
        assertThat(level(rule, "5").fullQuantity()).isEqualByComparingTo("5");
    }

    @Test
    void testNearestExpiry_ReturnsEarliestDateIgnoringMissingDates() {
        List<FridgeItem> batches = List.of(
                fridgeItem(uuid(1), MILK, "1", TODAY.plusDays(5)),
                fridgeItem(uuid(2), MILK, "1", null),
                fridgeItem(uuid(3), MILK, "1", TODAY.plusDays(2)));
        StockLevel level = new StockLevel(MILK, null, batches, new BigDecimal("3"), BigDecimal.ZERO, BigDecimal.ZERO);

        assertEquals(TODAY.plusDays(2), level.nearestExpiry());
    }

    @Test
    void testNearestExpiry_NullWithoutDates() {
        List<FridgeItem> batches = List.of(fridgeItem(uuid(1), MILK, "1", null));
        StockLevel level = new StockLevel(MILK, null, batches, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.ZERO);

        assertNull(level.nearestExpiry());
    }

    @Test
    void testDaysLeft_NullWhenNotUsed() {
        assertNull(level(null, "2").daysLeft());
    }

    @Test
    void testDaysLeft_RoundsDown() {
        StockLevel level = new StockLevel(MILK, null, List.of(), new BigDecimal("5"), BigDecimal.ZERO, new BigDecimal("2"));

        assertEquals(2, level.daysLeft());
    }

    private static StockLevel level(StockRule rule, String quantity) {
        return new StockLevel(MILK, rule, List.of(), new BigDecimal(quantity), BigDecimal.ZERO, BigDecimal.ZERO);
    }
}
