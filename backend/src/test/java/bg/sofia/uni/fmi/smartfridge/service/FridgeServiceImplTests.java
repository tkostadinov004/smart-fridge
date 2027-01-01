package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.exception.fridge.BatchNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.fridge.InsufficientFridgeStockException;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeEvent;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.repository.FridgeEventRepository;
import bg.sofia.uni.fmi.smartfridge.repository.FridgeItemRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ProductRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.TODAY;
import static bg.sofia.uni.fmi.smartfridge.TestData.fridgeItem;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class FridgeServiceImplTests {
    @Mock
    private HouseholdGuard guard;
    @Mock
    private ProductRepository products;
    @Mock
    private FridgeItemRepository items;
    @Mock
    private FridgeEventRepository events;

    private FridgeServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new FridgeServiceImpl(guard, products, items, events, CLOCK);
    }

    @Test
    void testAdd_ThrowsOnInvisibleProduct() {
        when(products.findVisibleById(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.add(OWNER, MILK_ID, BigDecimal.ONE, null, null))
                .hasMessage(ExceptionMessages.Product.productNotFound())
                .isExactlyInstanceOf(ProductNotFoundException.class);

        verify(guard, times(1)).lock(HOUSEHOLD_ID);
        verify(items, never()).save(any());
    }

    @Test
    void testAdd_UsesShelfLifeWhenNoExpiryIsGiven() {
        Product milk = milk();
        when(products.findVisibleById(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.of(milk));

        service.add(OWNER, MILK_ID, new BigDecimal("2"), " Fresh ", null);

        ArgumentCaptor<FridgeItem> itemCaptor = ArgumentCaptor.forClass(FridgeItem.class);
        verify(items, times(1)).save(itemCaptor.capture());
        assertEquals(HOUSEHOLD_ID, itemCaptor.getValue().getHouseholdId());
        assertSame(milk, itemCaptor.getValue().getProduct());
        assertEquals("Fresh", itemCaptor.getValue().getBrand());
        assertThat(itemCaptor.getValue().getQuantity()).isEqualByComparingTo("2");
        assertEquals(TODAY.plusDays(milk.getShelfLifeDays()), itemCaptor.getValue().getExpiresOn());
        assertEquals(NOW, itemCaptor.getValue().getAddedAt());

        FridgeEvent event = savedEvent();
        assertEquals(EventType.ADDED, event.getType());
        assertEquals(OWNER.name(), event.getActor());
        assertThat(event.getQuantity()).isEqualByComparingTo("2");
    }

    @Test
    void testAdd_KeepsGivenExpiryAndDropsBlankBrand() {
        when(products.findVisibleById(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.of(milk()));

        service.add(OWNER, MILK_ID, BigDecimal.ONE, " ", TODAY.plusDays(1));

        ArgumentCaptor<FridgeItem> itemCaptor = ArgumentCaptor.forClass(FridgeItem.class);
        verify(items, times(1)).save(itemCaptor.capture());
        assertNull(itemCaptor.getValue().getBrand());
        assertEquals(TODAY.plusDays(1), itemCaptor.getValue().getExpiresOn());
    }

    @Test
    void testConsume_ThrowsWhenProductIsNotInFridge() {
        when(items.findByProduct(HOUSEHOLD_ID, MILK_ID)).thenReturn(List.of());

        assertThatThrownBy(() -> service.consume(OWNER, MILK_ID, BigDecimal.ONE, false, null))
                .hasMessage(ExceptionMessages.Fridge.notInFridge())
                .isExactlyInstanceOf(InsufficientFridgeStockException.class);
    }

    @Test
    void testConsume_ThrowsWhenFridgeHasNotEnough() {
        when(items.findByProduct(HOUSEHOLD_ID, MILK_ID)).thenReturn(List.of(fridgeItem(uuid(1), milk(), "1", TODAY)));

        assertThatThrownBy(() -> service.consume(OWNER, MILK_ID, new BigDecimal("2"), false, null))
                .hasMessage(ExceptionMessages.Fridge.notEnough("1 l", "Milk"))
                .isExactlyInstanceOf(InsufficientFridgeStockException.class);

        verify(items, never()).delete(any());
        verify(events, never()).save(any());
    }

    @Test
    void testConsume_TakesFromEarliestExpiringBatchesFirst() {
        Product milk = milk();
        FridgeItem late = fridgeItem(uuid(1), milk, "1", TODAY.plusDays(5));
        FridgeItem early = fridgeItem(uuid(2), milk, "1", TODAY.plusDays(1));
        FridgeItem noExpiry = fridgeItem(uuid(3), milk, "1", null);
        when(items.findByProduct(HOUSEHOLD_ID, MILK_ID)).thenReturn(List.of(late, noExpiry, early));

        service.consume(OWNER, MILK_ID, new BigDecimal("1.5"), false, "breakfast");

        verify(items, times(1)).delete(early);
        verify(items, never()).delete(late);
        assertThat(late.getQuantity()).isEqualByComparingTo("0.5");
        assertThat(noExpiry.getQuantity()).isEqualByComparingTo("1");

        FridgeEvent event = savedEvent();
        assertEquals(EventType.CONSUMED, event.getType());
        assertThat(event.getQuantity()).isEqualByComparingTo("1.5");
        assertEquals("breakfast", event.getNote());
        assertEquals(NOW, event.getOccurredAt());
    }

    @Test
    void testConsume_RecordsThrownAwayProductAsRemoved() {
        when(items.findByProduct(HOUSEHOLD_ID, MILK_ID)).thenReturn(List.of(fridgeItem(uuid(1), milk(), "1", TODAY)));

        service.consume(OWNER, MILK_ID, BigDecimal.ONE, true, null);

        assertEquals(EventType.REMOVED, savedEvent().getType());
    }

    @Test
    void testCorrect_ThrowsOnUnknownBatch() {
        when(items.findByIdAndHouseholdId(uuid(5), HOUSEHOLD_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.correct(OWNER, uuid(5), BigDecimal.ONE, TODAY))
                .hasMessage(ExceptionMessages.Fridge.batchNotFound())
                .isExactlyInstanceOf(BatchNotFoundException.class);
    }

    @Test
    void testCorrect_RemovesBatchWhenQuantityIsZero() {
        FridgeItem item = fridgeItem(uuid(5), milk(), "2", TODAY);
        when(items.findByIdAndHouseholdId(uuid(5), HOUSEHOLD_ID)).thenReturn(Optional.of(item));

        service.correct(OWNER, uuid(5), BigDecimal.ZERO, TODAY);

        verify(items, times(1)).delete(item);
        FridgeEvent event = savedEvent();
        assertEquals(EventType.CORRECTED, event.getType());
        assertEquals("Before correction: 2 l", event.getNote());
    }

    @Test
    void testCorrect_UpdatesBatch() {
        FridgeItem item = fridgeItem(uuid(5), milk(), "2", TODAY);
        when(items.findByIdAndHouseholdId(uuid(5), HOUSEHOLD_ID)).thenReturn(Optional.of(item));

        service.correct(OWNER, uuid(5), new BigDecimal("1.5"), TODAY.plusDays(3));

        verify(items, never()).delete(any());
        assertThat(item.getQuantity()).isEqualByComparingTo("1.5");
        assertEquals(TODAY.plusDays(3), item.getExpiresOn());
    }

    private FridgeEvent savedEvent() {
        ArgumentCaptor<FridgeEvent> captor = ArgumentCaptor.forClass(FridgeEvent.class);
        verify(events, times(1)).save(captor.capture());
        assertEquals(HOUSEHOLD_ID, captor.getValue().getHouseholdId());
        return captor.getValue();
    }
}
