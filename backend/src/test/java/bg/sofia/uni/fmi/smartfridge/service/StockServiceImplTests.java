package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeEvent;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.repository.FridgeEventRepository;
import bg.sofia.uni.fmi.smartfridge.repository.FridgeItemRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.StockRuleRepository;
import bg.sofia.uni.fmi.smartfridge.service.engine.StockLevel;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.TODAY;
import static bg.sofia.uni.fmi.smartfridge.TestData.butter;
import static bg.sofia.uni.fmi.smartfridge.TestData.fridgeItem;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.offer;
import static bg.sofia.uni.fmi.smartfridge.TestData.order;
import static bg.sofia.uni.fmi.smartfridge.TestData.orderLine;
import static bg.sofia.uni.fmi.smartfridge.TestData.shop;
import static bg.sofia.uni.fmi.smartfridge.TestData.stockRule;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class StockServiceImplTests {
    private static final Instant HISTORY_START = NOW.minus(Duration.ofDays(28));

    @Mock
    private FridgeItemRepository items;
    @Mock
    private FridgeEventRepository events;
    @Mock
    private StockRuleRepository rules;
    @Mock
    private PurchaseOrderRepository orders;

    private StockServiceImpl service;

    private final Product milk = milk();
    private final Product butter = butter();

    @BeforeEach
    void setUp() {
        service = new StockServiceImpl(items, events, rules, orders, CLOCK);
    }

    @Test
    void testLevels_EmptyHousehold() {
        when(items.findByHousehold(HOUSEHOLD_ID)).thenReturn(List.of());
        when(rules.findByHousehold(HOUSEHOLD_ID)).thenReturn(List.of());
        when(orders.findByStatuses(HOUSEHOLD_ID, OrderStatus.OPEN)).thenReturn(List.of());
        when(events.findSince(HOUSEHOLD_ID, HISTORY_START)).thenReturn(List.of());

        assertTrue(service.levels(HOUSEHOLD_ID).isEmpty());
    }

    @Test
    void testLevels_CombinesBatchesRulesAndOpenOrders() {
        FridgeItem late = fridgeItem(uuid(1), milk, "1", TODAY.plusDays(4));
        FridgeItem early = fridgeItem(uuid(2), milk, "0.5", TODAY.plusDays(1));
        StockRule butterRule = stockRule(butter, "1", RefillMode.UP_TO, "2");
        PurchaseOrder open = order(ORDER_ID, shop(), OrderStatus.PAID, orderLine(uuid(1), offer(uuid(1), shop(), milk, "A", "1", "2", 10), 2));
        when(items.findByHousehold(HOUSEHOLD_ID)).thenReturn(List.of(late, early));
        when(rules.findByHousehold(HOUSEHOLD_ID)).thenReturn(List.of(butterRule));
        when(orders.findByStatuses(HOUSEHOLD_ID, OrderStatus.OPEN)).thenReturn(List.of(open));
        when(events.findSince(HOUSEHOLD_ID, HISTORY_START)).thenReturn(List.of());

        List<StockLevel> levels = service.levels(HOUSEHOLD_ID);

        assertEquals(2, levels.size());
        StockLevel milkLevel = levels.get(0);
        assertSame(milk, milkLevel.product());
        assertNull(milkLevel.rule());
        assertEquals(List.of(early, late), milkLevel.batches());
        assertThat(milkLevel.quantity()).isEqualByComparingTo("1.5");
        assertThat(milkLevel.onOrder()).isEqualByComparingTo("2");

        StockLevel butterLevel = levels.get(1);
        assertSame(butter, butterLevel.product());
        assertSame(butterRule, butterLevel.rule());
        assertTrue(butterLevel.batches().isEmpty());
        assertThat(butterLevel.quantity()).isEqualByComparingTo("0");
        assertThat(butterLevel.onOrder()).isEqualByComparingTo("0");
    }

    @Test
    void testLevels_IgnoresGivenOrders() {
        PurchaseOrder open = order(ORDER_ID, shop(), OrderStatus.SCHEDULED, orderLine(uuid(1), offer(uuid(1), shop(), milk, "A", "1", "2", 10), 2));
        when(items.findByHousehold(HOUSEHOLD_ID)).thenReturn(List.of(fridgeItem(uuid(1), milk, "1", TODAY)));
        when(rules.findByHousehold(HOUSEHOLD_ID)).thenReturn(List.of());
        when(orders.findByStatuses(HOUSEHOLD_ID, OrderStatus.OPEN)).thenReturn(List.of(open));
        when(events.findSince(HOUSEHOLD_ID, HISTORY_START)).thenReturn(List.of());

        List<StockLevel> levels = service.levels(HOUSEHOLD_ID, Set.of(ORDER_ID));

        assertThat(levels.get(0).onOrder()).isEqualByComparingTo("0");
    }

    @Test
    void testLevels_ComputesDailyUseFromConsumption() {
        when(items.findByHousehold(HOUSEHOLD_ID)).thenReturn(List.of(
                fridgeItem(uuid(1), milk, "2", TODAY), fridgeItem(uuid(2), butter, "1", TODAY)));
        when(rules.findByHousehold(HOUSEHOLD_ID)).thenReturn(List.of());
        when(orders.findByStatuses(HOUSEHOLD_ID, OrderStatus.OPEN)).thenReturn(List.of());
        when(events.findSince(HOUSEHOLD_ID, HISTORY_START)).thenReturn(List.of(
                event(milk, EventType.CONSUMED, "3", 1),
                event(milk, EventType.CONSUMED, "3", 6),
                event(milk, EventType.ADDED, "10", 5),
                event(butter, EventType.CONSUMED, "1", 2)));

        List<StockLevel> levels = service.levels(HOUSEHOLD_ID);

        assertThat(levels.get(0).dailyUse()).isEqualByComparingTo("1");
        assertThat(levels.get(1).dailyUse()).isEqualByComparingTo("0");
    }

    private static FridgeEvent event(Product product, EventType type, String quantity, int daysAgo) {
        FridgeEvent event = new FridgeEvent();
        event.setHouseholdId(HOUSEHOLD_ID);
        event.setProduct(product);
        event.setType(type);
        event.setQuantity(new BigDecimal(quantity));
        event.setOccurredAt(NOW.minus(Duration.ofDays(daysAgo)));
        return event;
    }
}
