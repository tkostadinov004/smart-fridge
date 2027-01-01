package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.BatchDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeEventDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.StockDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeEvent;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.repository.FridgeEventRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.StockService;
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
import java.util.UUID;
import java.util.stream.IntStream;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.TODAY;
import static bg.sofia.uni.fmi.smartfridge.TestData.fridgeItem;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.stockRule;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static bg.sofia.uni.fmi.smartfridge.TestData.withId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class FridgeViewServiceImplTests {
    private static final Instant HISTORY_START = NOW.minus(Duration.ofDays(30));

    @Mock
    private StockService stock;
    @Mock
    private FridgeEventRepository events;

    private FridgeViewServiceImpl service;

    private final Product milk = milk();

    @BeforeEach
    void setUp() {
        service = new FridgeViewServiceImpl(stock, events, CLOCK);
    }

    private FridgeEvent event(UUID id, EventType type) {
        FridgeEvent event = new FridgeEvent();
        event.setHouseholdId(HOUSEHOLD_ID);
        event.setProduct(milk);
        event.setType(type);
        event.setQuantity(BigDecimal.ONE);
        event.setActor("Owner");
        event.setOccurredAt(NOW);
        return withId(event, id);
    }

    @Test
    void testStock_EmptyFridge() {
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of());

        assertTrue(service.stock(HOUSEHOLD_ID).isEmpty());
    }

    @Test
    void testStock_MapsLevelWithRuleAndBatches() {
        StockRule rule = stockRule(milk, "1", RefillMode.UP_TO, "3");
        FridgeItem first = fridgeItem(uuid(1), milk, "0.5", TODAY.plusDays(2));
        FridgeItem second = fridgeItem(uuid(2), milk, "0.25", TODAY.plusDays(5));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(new StockLevel(milk, rule, List.of(first, second),
                new BigDecimal("0.75"), BigDecimal.ZERO, new BigDecimal("0.25"))));

        List<StockDetailsDTO> result = service.stock(HOUSEHOLD_ID);

        assertThat(result).singleElement().satisfies(details -> {
            assertEquals(MILK_ID, details.productId());
            assertEquals("Milk", details.name());
            assertEquals(Category.DAIRY, details.category());
            assertEquals("l", details.unit());
            assertThat(details.quantity()).isEqualByComparingTo("0.75");
            assertThat(details.fullQuantity()).isEqualByComparingTo("3");
            assertTrue(details.low());
            assertEquals(TODAY.plusDays(2), details.nearestExpiry());
            assertEquals(3, details.daysLeft());
            assertEquals(RefillMode.UP_TO, details.rule().refillMode());
            assertThat(details.batches()).extracting(BatchDTO::id).containsExactly(uuid(1), uuid(2));
        });
    }

    @Test
    void testStock_MapsLevelWithoutRule() {
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(new StockLevel(milk, null, List.of(),
                new BigDecimal("2"), BigDecimal.ZERO, BigDecimal.ZERO)));

        StockDetailsDTO details = service.stock(HOUSEHOLD_ID).getFirst();

        assertNull(details.rule());
        assertFalse(details.low());
        assertNull(details.daysLeft());
        assertNull(details.nearestExpiry());
    }

    @Test
    void testEvents_ReturnsEventsOfTheLastThirtyDays() {
        when(events.findSince(HOUSEHOLD_ID, HISTORY_START))
                .thenReturn(List.of(event(uuid(2), EventType.CONSUMED), event(uuid(1), EventType.ADDED)));

        List<FridgeEventDTO> result = service.events(HOUSEHOLD_ID);

        assertThat(result).extracting(FridgeEventDTO::type).containsExactly(EventType.CONSUMED, EventType.ADDED);
        assertEquals("Milk", result.getFirst().product());
        assertEquals("Owner", result.getFirst().actor());
    }

    @Test
    void testEvents_KeepsAtMostTwoHundredEvents() {
        List<FridgeEvent> many = IntStream.rangeClosed(1, 250)
                .mapToObj(id -> event(uuid(id), EventType.ADDED)).toList();
        when(events.findSince(HOUSEHOLD_ID, HISTORY_START)).thenReturn(many);

        assertEquals(200, service.events(HOUSEHOLD_ID).size());
    }
}
