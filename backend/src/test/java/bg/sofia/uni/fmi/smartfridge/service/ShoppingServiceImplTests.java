package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.output.shopping.LowStockItemDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.shopping.ShoppingListDTO;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.ShoppingItemAlreadyOrderedException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.ShoppingItemNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingItem;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingStatus;
import bg.sofia.uni.fmi.smartfridge.repository.ProductRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ShoppingItemRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReplenishmentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.StockService;
import bg.sofia.uni.fmi.smartfridge.service.engine.StockLevel;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.butter;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.stockRule;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static bg.sofia.uni.fmi.smartfridge.TestData.withId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ShoppingServiceImplTests {
    private static final UUID ITEM_ID = uuid(7);

    @Mock
    private HouseholdGuard guard;
    @Mock
    private ShoppingItemRepository items;
    @Mock
    private ProductRepository products;
    @Mock
    private StockService stock;
    @Mock
    private ReplenishmentService replenishment;
    @Mock
    private JournalService journal;

    private ShoppingServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ShoppingServiceImpl(guard, items, products, stock, replenishment, journal, CLOCK);
    }

    @Test
    void testGet_ListsOnlyLowProductsWithTheirSnooze() {
        Product milk = milk();
        StockRule snoozed = stockRule(milk, "1", RefillMode.UP_TO, "3");
        snoozed.setSnoozedUntil(NOW.plus(Duration.ofDays(1)));
        StockLevel low = new StockLevel(milk, snoozed, List.of(), new BigDecimal("0.5"), BigDecimal.ONE, BigDecimal.ZERO);
        StockLevel full = new StockLevel(butter(), stockRule(butter(), "1", RefillMode.UP_TO, "3"), List.of(),
                new BigDecimal("2"), BigDecimal.ZERO, BigDecimal.ZERO);
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(low, full));
        when(items.findByStatuses(HOUSEHOLD_ID, EnumSet.allOf(ShoppingStatus.class))).thenReturn(List.of());
        when(replenishment.compare(OWNER)).thenReturn(List.of());

        ShoppingListDTO result = service.get(OWNER);

        assertEquals(1, result.low().size());
        LowStockItemDTO item = result.low().get(0);
        assertEquals(MILK_ID, item.productId());
        assertEquals("Milk", item.product());
        assertThat(item.quantity()).isEqualByComparingTo("2.5");
        assertThat(item.onOrder()).isEqualByComparingTo("1");
        assertEquals(snoozed.getSnoozedUntil(), item.snoozedUntil());
        assertTrue(result.items().isEmpty());
        assertTrue(result.quotes().isEmpty());
    }

    @Test
    void testGet_HidesExpiredSnooze() {
        StockRule rule = stockRule(milk(), "1", RefillMode.UP_TO, "3");
        rule.setSnoozedUntil(NOW.minus(Duration.ofDays(1)));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(
                new StockLevel(milk(), rule, List.of(), BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO)));
        when(items.findByStatuses(HOUSEHOLD_ID, EnumSet.allOf(ShoppingStatus.class))).thenReturn(List.of());
        when(replenishment.compare(OWNER)).thenReturn(List.of());

        assertNull(service.get(OWNER).low().get(0).snoozedUntil());
    }

    @Test
    void testAdd_ThrowsOnInvisibleProduct() {
        when(products.findVisibleById(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.add(OWNER, MILK_ID, BigDecimal.ONE, null))
                .hasMessage(ExceptionMessages.Product.productNotFound())
                .isExactlyInstanceOf(ProductNotFoundException.class);

        verify(items, never()).save(any());
    }

    @Test
    void testAdd_OwnerItemIsAccepted() {
        when(products.findVisibleById(HOUSEHOLD_ID, MILK_ID)).thenReturn(Optional.of(milk()));

        service.add(OWNER, MILK_ID, new BigDecimal("2"), " for guests ");

        ShoppingItem item = savedItem();
        assertEquals(ShoppingStatus.ACCEPTED, item.getStatus());
        assertEquals(OWNER.name(), item.getAddedBy());
        assertEquals("for guests", item.getNote());
        assertEquals(NOW, item.getCreatedAt());
        verifyNoInteractions(journal);
    }

    @Test
    void testPut_MemberItemIsProposedAndOwnerIsNotified() {
        service.put(MEMBER, milk(), new BigDecimal("2"), " ");

        ShoppingItem item = savedItem();
        assertEquals(ShoppingStatus.PROPOSED, item.getStatus());
        assertTrue(item.isSuggested());
        assertNull(item.getNote());
        verify(journal, times(1)).notify(HOUSEHOLD_ID, NotificationType.STOCK, "Member suggests \"Milk\"",
                "2 l. Accept the suggestion in the shopping list.", null);
    }

    @Test
    void testAccept_ThrowsForMember() {
        assertThatThrownBy(() -> service.accept(MEMBER, ITEM_ID))
                .hasMessage(ExceptionMessages.Auth.ownerOnly())
                .isExactlyInstanceOf(NotHouseholdOwnerException.class);

        verifyNoInteractions(items);
    }

    @Test
    void testAccept_ThrowsOnUnknownItem() {
        when(items.findByIdAndHouseholdId(ITEM_ID, HOUSEHOLD_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.accept(OWNER, ITEM_ID))
                .hasMessage(ExceptionMessages.Shopping.shoppingItemNotFound())
                .isExactlyInstanceOf(ShoppingItemNotFoundException.class);
    }

    @Test
    void testAccept_AcceptsSuggestion() {
        ShoppingItem item = item(ShoppingStatus.PROPOSED);
        item.setSuggested(true);
        when(items.findByIdAndHouseholdId(ITEM_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(item));

        service.accept(OWNER, ITEM_ID);

        assertEquals(ShoppingStatus.ACCEPTED, item.getStatus());
        assertFalse(item.isSuggested());
    }

    @Test
    void testAccept_KeepsOrderedItemOrdered() {
        ShoppingItem item = item(ShoppingStatus.ORDERED);
        when(items.findByIdAndHouseholdId(ITEM_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(item));

        service.accept(OWNER, ITEM_ID);

        assertEquals(ShoppingStatus.ORDERED, item.getStatus());
    }

    @Test
    void testRemove_ThrowsWhenItemIsOrdered() {
        ShoppingItem item = item(ShoppingStatus.ORDERED);
        item.setOrderId(uuid(5));
        when(items.findByIdAndHouseholdId(ITEM_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(item));

        assertThatThrownBy(() -> service.remove(OWNER, ITEM_ID))
                .hasMessage(ExceptionMessages.Shopping.alreadyOrdered(uuid(5)))
                .isExactlyInstanceOf(ShoppingItemAlreadyOrderedException.class);

        verify(items, never()).delete(any());
    }

    @Test
    void testRemove_ThrowsWhenMemberRemovesAcceptedItem() {
        when(items.findByIdAndHouseholdId(ITEM_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(item(ShoppingStatus.ACCEPTED)));

        assertThatThrownBy(() -> service.remove(MEMBER, ITEM_ID))
                .hasMessage(ExceptionMessages.Auth.ownerOnly())
                .isExactlyInstanceOf(NotHouseholdOwnerException.class);

        verify(items, never()).delete(any());
    }

    @Test
    void testRemove_MemberRemovesSuggestion() {
        ShoppingItem item = item(ShoppingStatus.PROPOSED);
        when(items.findByIdAndHouseholdId(ITEM_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(item));

        service.remove(MEMBER, ITEM_ID);

        verify(items, times(1)).delete(item);
    }

    @Test
    void testRemove_OwnerRemovesAcceptedItem() {
        ShoppingItem item = item(ShoppingStatus.ACCEPTED);
        when(items.findByIdAndHouseholdId(ITEM_ID, HOUSEHOLD_ID)).thenReturn(Optional.of(item));

        service.remove(OWNER, ITEM_ID);

        verify(items, times(1)).delete(item);
    }

    private static ShoppingItem item(ShoppingStatus status) {
        ShoppingItem item = new ShoppingItem();
        item.setHouseholdId(HOUSEHOLD_ID);
        item.setProduct(butter());
        item.setQuantity(BigDecimal.ONE);
        item.setStatus(status);
        return withId(item, ITEM_ID);
    }

    private ShoppingItem savedItem() {
        ArgumentCaptor<ShoppingItem> captor = ArgumentCaptor.forClass(ShoppingItem.class);
        verify(items, times(1)).save(captor.capture());
        assertEquals(HOUSEHOLD_ID, captor.getValue().getHouseholdId());
        assertEquals(MILK_ID, captor.getValue().getProduct().getId());
        assertThat(captor.getValue().getQuantity()).isEqualByComparingTo("2");
        return captor.getValue();
    }
}
