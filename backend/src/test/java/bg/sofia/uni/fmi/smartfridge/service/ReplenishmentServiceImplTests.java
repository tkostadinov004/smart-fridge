package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.policy.PolicyNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.NothingToOrderException;
import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Offer;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderOrigin;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.policy.GroupingMode;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingItem;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingStatus;
import bg.sofia.uni.fmi.smartfridge.repository.MerchantRepository;
import bg.sofia.uni.fmi.smartfridge.repository.NotificationRepository;
import bg.sofia.uni.fmi.smartfridge.repository.OfferRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PolicyRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ShoppingItemRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderDecisionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.StockService;
import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner;
import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner.Quote;
import bg.sofia.uni.fmi.smartfridge.service.engine.StockLevel;
import bg.sofia.uni.fmi.smartfridge.utils.Constants;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;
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
import java.util.Set;
import java.util.UUID;

import static bg.sofia.uni.fmi.smartfridge.TestData.BUTTER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.MERCHANT_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MILK_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.TODAY;
import static bg.sofia.uni.fmi.smartfridge.TestData.butter;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.offer;
import static bg.sofia.uni.fmi.smartfridge.TestData.order;
import static bg.sofia.uni.fmi.smartfridge.TestData.policy;
import static bg.sofia.uni.fmi.smartfridge.TestData.shop;
import static bg.sofia.uni.fmi.smartfridge.TestData.stockRule;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static bg.sofia.uni.fmi.smartfridge.TestData.withId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.startsWith;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ReplenishmentServiceImplTests {
    private static final UUID DRAFT_ID = uuid(200);
    private static final EnumSet<OrderStatus> DRAFT_STATUSES =
            EnumSet.of(OrderStatus.AWAITING_APPROVAL, OrderStatus.SCHEDULED);
    private static final EnumSet<ShoppingStatus> LISTED_STATUSES =
            EnumSet.of(ShoppingStatus.ACCEPTED, ShoppingStatus.ORDERED);

    @Mock
    private HouseholdGuard guard;
    @Mock
    private StockService stock;
    @Mock
    private OrderDecisionService decider;
    @Mock
    private JournalService journal;
    @Mock
    private PolicyRepository policies;
    @Mock
    private MerchantRepository merchants;
    @Mock
    private OfferRepository offers;
    @Mock
    private PurchaseOrderRepository orders;
    @Mock
    private ShoppingItemRepository shopping;
    @Mock
    private NotificationRepository notifications;

    private ReplenishmentServiceImpl service;

    private final Product milk = milk();
    private final Product butter = butter();
    private final Merchant shop = shop();
    private final Offer milkOffer = offer(uuid(1), shop, milk, "Meadow", "1", "2", 50);
    private final StockRule milkRule = stockRule(milk, "1", RefillMode.UP_TO, "3");
    private Policy policy;

    @BeforeEach
    void setUp() {
        service = new ReplenishmentServiceImpl(guard, stock, new BasketPlanner(), decider, journal, policies,
                merchants, offers, orders, shopping, notifications, CLOCK);
        policy = policy();
        policy.setGroupingMode(GroupingMode.IMMEDIATE);
        policy.getAllowedMerchantIds().add(MERCHANT_ID);
    }

    private StockLevel level(Product product, StockRule rule, String quantity, String onOrder) {
        return new StockLevel(product, rule, List.of(), new BigDecimal(quantity), new BigDecimal(onOrder),
                BigDecimal.ZERO);
    }

    private StockLevel lowMilk() {
        return level(milk, milkRule, "0.5", "0");
    }

    private ShoppingItem listedButter() {
        ShoppingItem item = new ShoppingItem();
        item.setHouseholdId(HOUSEHOLD_ID);
        item.setProduct(butter);
        item.setQuantity(BigDecimal.ONE);
        item.setStatus(ShoppingStatus.ACCEPTED);
        item.setAddedBy("Member");
        return withId(item, uuid(5));
    }

    private void decideAs(OrderStatus status) {
        doAnswer(invocation -> {
            PurchaseOrder order = invocation.getArgument(0);
            order.setStatus(status);
            order.setDecisionNote("Decided.");
            return null;
        }).when(decider).decide(any(PurchaseOrder.class), eq(policy));
        when(orders.save(any(PurchaseOrder.class))).thenAnswer(invocation -> withId(invocation.getArgument(0), ORDER_ID));
    }

    private void stubEvaluate(List<PurchaseOrder> drafts, Set<UUID> draftIds, List<ShoppingItem> listed,
                              List<Offer> available) {
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(lowMilk()));
        when(orders.findByStatuses(HOUSEHOLD_ID, DRAFT_STATUSES)).thenReturn(drafts);
        when(stock.levels(HOUSEHOLD_ID, draftIds)).thenReturn(List.of(lowMilk()));
        when(shopping.findByStatuses(HOUSEHOLD_ID, LISTED_STATUSES)).thenReturn(listed);
        when(merchants.findAll()).thenReturn(List.of(shop));
        when(offers.findForProducts(any())).thenReturn(available);
    }

    @Test
    void testEvaluate_ThrowsWhenPolicyIsMissing() {
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.evaluate(HOUSEHOLD_ID))
                .hasMessage(ExceptionMessages.Policy.policyNotFound())
                .isExactlyInstanceOf(PolicyNotFoundException.class);
        verify(guard, times(1)).lock(HOUSEHOLD_ID);
    }

    @Test
    void testEvaluate_DoesNothingDuringVacation() {
        policy.setVacationUntil(TODAY);
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));

        assertTrue(service.evaluate(HOUSEHOLD_ID).isEmpty());
        verifyNoInteractions(stock, orders);
    }

    @Test
    void testEvaluate_DoesNothingWhenStockIsEnough() {
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(level(milk, milkRule, "2", "0")));

        assertTrue(service.evaluate(HOUSEHOLD_ID).isEmpty());
        verifyNoInteractions(orders);
    }

    @Test
    void testEvaluate_DoesNothingWhenRuleIsSnoozed() {
        milkRule.setSnoozedUntil(NOW.plus(Duration.ofDays(1)));
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(lowMilk()));

        assertTrue(service.evaluate(HOUSEHOLD_ID).isEmpty());
        verifyNoInteractions(orders);
    }

    @Test
    void testEvaluate_DoesNothingWhenProductIsAlreadyOnOrder() {
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(level(milk, milkRule, "0.5", "1")));

        assertTrue(service.evaluate(HOUSEHOLD_ID).isEmpty());
        verifyNoInteractions(orders);
    }

    @Test
    void testEvaluate_CreatesScheduledOrder() {
        stubEvaluate(List.of(), Set.of(), List.of(), List.of(milkOffer));
        decideAs(OrderStatus.SCHEDULED);

        assertEquals(List.of(ORDER_ID), service.evaluate(HOUSEHOLD_ID));

        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(orders, times(1)).save(captor.capture());
        PurchaseOrder saved = captor.getValue();
        assertEquals(HOUSEHOLD_ID, saved.getHouseholdId());
        assertEquals(OrderOrigin.AUTO, saved.getOrigin());
        assertEquals(NOW, saved.getCreatedAt());
        assertEquals("Milk", saved.getTriggerNote());
        assertThat(saved.getSubtotal()).isEqualByComparingTo("6");
        assertThat(saved.getDeliveryFee()).isEqualByComparingTo("3");
        assertThat(saved.getTotal()).isEqualByComparingTo("9");
        assertThat(saved.getLines()).singleElement().satisfies(line -> {
            assertEquals(milk, line.getProduct());
            assertEquals(milkOffer, line.getOffer());
            assertEquals(3, line.getPacks());
            assertEquals("Stock 0,5 l, minimum 1 l.", line.getReason());
        });
        verify(journal, times(1)).audit(eq(HOUSEHOLD_ID), eq(Constants.SYSTEM_ACTOR), eq("Order created"),
                anyString(), eq(ORDER_ID));
        verify(journal, times(1)).notify(eq(HOUSEHOLD_ID), eq(NotificationType.SCHEDULED),
                eq("Order #" + TextUtils.orderCode(ORDER_ID) + " will proceed on its own"), anyString(), eq(ORDER_ID));
    }

    @Test
    void testEvaluate_NotifiesWhenOrderAwaitsApproval() {
        stubEvaluate(List.of(), Set.of(), List.of(), List.of(milkOffer));
        decideAs(OrderStatus.AWAITING_APPROVAL);

        service.evaluate(HOUSEHOLD_ID);

        verify(journal, times(1)).notify(eq(HOUSEHOLD_ID), eq(NotificationType.APPROVAL),
                eq("Order #" + TextUtils.orderCode(ORDER_ID) + " is waiting for approval"), anyString(), eq(ORDER_ID));
    }

    @Test
    void testEvaluate_AddsAcceptedShoppingItemsToTheOrder() {
        ShoppingItem item = listedButter();
        Offer butterOffer = offer(uuid(2), shop, butter, "Gold", "0.5", "4", 50);
        stubEvaluate(List.of(), Set.of(), List.of(item), List.of(milkOffer, butterOffer));
        decideAs(OrderStatus.SCHEDULED);

        assertEquals(List.of(ORDER_ID), service.evaluate(HOUSEHOLD_ID));

        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(orders, times(1)).save(captor.capture());
        assertEquals(2, captor.getValue().getLines().size());
        assertEquals("Milk, Butter", captor.getValue().getTriggerNote());
        assertEquals(ShoppingStatus.ORDERED, item.getStatus());
        assertEquals(ORDER_ID, item.getOrderId());
    }

    @Test
    void testEvaluate_MergesUntouchedAutomaticDraft() {
        PurchaseOrder draft = order(DRAFT_ID, shop, OrderStatus.AWAITING_APPROVAL);
        stubEvaluate(List.of(draft), Set.of(DRAFT_ID), List.of(), List.of(milkOffer));
        when(shopping.findByOrderId(DRAFT_ID)).thenReturn(List.of());
        when(notifications.findByHouseholdIdAndOrderId(HOUSEHOLD_ID, DRAFT_ID)).thenReturn(List.of());
        decideAs(OrderStatus.SCHEDULED);

        assertEquals(List.of(ORDER_ID), service.evaluate(HOUSEHOLD_ID));

        verify(orders, times(1)).delete(draft);
        verify(journal, times(1)).audit(eq(HOUSEHOLD_ID), eq(Constants.SYSTEM_ACTOR), eq("Draft merged"),
                anyString(), eq(DRAFT_ID));
    }

    @Test
    void testEvaluate_KeepsEditedDraft() {
        PurchaseOrder draft = order(DRAFT_ID, shop, OrderStatus.AWAITING_APPROVAL);
        draft.setEdited(true);
        stubEvaluate(List.of(draft), Set.of(), List.of(), List.of(milkOffer));
        decideAs(OrderStatus.SCHEDULED);

        service.evaluate(HOUSEHOLD_ID);

        verify(orders, never()).delete(any(PurchaseOrder.class));
    }

    @Test
    void testEvaluate_GroupedWaitsForMoreItems() {
        policy.setGroupingMode(GroupingMode.GROUPED);
        policy.setGroupMinItems(3);
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(lowMilk()));
        when(orders.findByStatuses(HOUSEHOLD_ID, DRAFT_STATUSES)).thenReturn(List.of());
        when(stock.levels(HOUSEHOLD_ID, Set.of())).thenReturn(List.of(lowMilk()));
        when(shopping.findByStatuses(HOUSEHOLD_ID, LISTED_STATUSES)).thenReturn(List.of());

        assertTrue(service.evaluate(HOUSEHOLD_ID).isEmpty());
        verify(orders, never()).save(any(PurchaseOrder.class));
    }

    @Test
    void testEvaluate_GroupedOrdersWhenMinimumTotalIsReached() {
        policy.setGroupingMode(GroupingMode.GROUPED);
        policy.setGroupMinItems(3);
        policy.setGroupMinTotal(new BigDecimal("5"));
        stubEvaluate(List.of(), Set.of(), List.of(), List.of(milkOffer));
        decideAs(OrderStatus.SCHEDULED);

        assertEquals(List.of(ORDER_ID), service.evaluate(HOUSEHOLD_ID));
    }

    @Test
    void testEvaluate_ReportsProductThatCannotBeOrdered() {
        stubEvaluate(List.of(), Set.of(), List.of(), List.of());

        assertTrue(service.evaluate(HOUSEHOLD_ID).isEmpty());

        verify(orders, never()).save(any(PurchaseOrder.class));
        verify(journal, times(1)).notifyOnce(eq(HOUSEHOLD_ID), eq(NotificationType.STOCK),
                eq("\"Milk\" cannot be ordered"), anyString(), eq("unavailable-" + MILK_ID + "-" + TODAY));
    }

    @Test
    void testEvaluate_SkipsMerchantThatIsNotAllowed() {
        policy.getAllowedMerchantIds().clear();
        stubEvaluate(List.of(), Set.of(), List.of(), List.of(milkOffer));

        assertTrue(service.evaluate(HOUSEHOLD_ID).isEmpty());
        verify(orders, never()).save(any(PurchaseOrder.class));
    }

    @Test
    void testOrderNow_MemberOrdersSuggestionsAndOwnerIsNotified() {
        ShoppingItem item = listedButter();
        item.setStatus(ShoppingStatus.PROPOSED);
        item.setSuggested(true);
        Offer butterOffer = offer(uuid(2), shop, butter, "Gold", "1", "6", 50);
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(shopping.findByStatuses(HOUSEHOLD_ID, EnumSet.of(ShoppingStatus.PROPOSED, ShoppingStatus.ACCEPTED)))
                .thenReturn(List.of(item));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of());
        when(merchants.findAll()).thenReturn(List.of(shop));
        when(offers.findForProducts(List.of(BUTTER_ID))).thenReturn(List.of(butterOffer));
        decideAs(OrderStatus.AWAITING_APPROVAL);

        assertEquals(List.of(ORDER_ID), service.orderNow(MEMBER, null, null));

        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(orders, times(1)).save(captor.capture());
        assertEquals(OrderOrigin.MANUAL, captor.getValue().getOrigin());
        assertEquals(ShoppingStatus.ORDERED, item.getStatus());
        assertTrue(item.isSuggested());
        verify(journal, times(1)).notify(eq(HOUSEHOLD_ID), eq(NotificationType.APPROVAL), anyString(),
                startsWith("Requested by " + MEMBER.name() + ". "), eq(ORDER_ID));
    }

    @Test
    void testOrderNow_ThrowsWhenNothingIsNeeded() {
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(shopping.findByStatuses(HOUSEHOLD_ID, LISTED_STATUSES)).thenReturn(List.of());
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(level(milk, milkRule, "2", "0")));

        assertThatThrownBy(() -> service.orderNow(OWNER, null, null))
                .hasMessage(ExceptionMessages.Shopping.emptyList())
                .isExactlyInstanceOf(NothingToOrderException.class);
    }

    @Test
    void testOrderNow_ThrowsWhenNoMerchantCanFulfil() {
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(shopping.findByStatuses(HOUSEHOLD_ID, LISTED_STATUSES)).thenReturn(List.of());
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(lowMilk()));
        when(merchants.findAll()).thenReturn(List.of(shop));
        when(offers.findForProducts(List.of(MILK_ID))).thenReturn(List.of());

        assertThatThrownBy(() -> service.orderNow(OWNER, null, null))
                .hasMessage(ExceptionMessages.Shopping.noMerchant())
                .isExactlyInstanceOf(NothingToOrderException.class);
    }

    @Test
    void testOrderNow_ThrowsWhenBudgetIsTooLow() {
        BigDecimal maxTotal = new BigDecimal("5");
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(shopping.findByStatuses(HOUSEHOLD_ID, LISTED_STATUSES)).thenReturn(List.of());
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(lowMilk()));
        when(merchants.findAll()).thenReturn(List.of(shop));
        when(offers.findForProducts(List.of(MILK_ID))).thenReturn(List.of(milkOffer));

        assertThatThrownBy(() -> service.orderNow(OWNER, maxTotal, null))
                .hasMessage(ExceptionMessages.Shopping.budgetTooLow(TextUtils.money(maxTotal)))
                .isExactlyInstanceOf(NothingToOrderException.class);
        verify(journal, never()).notifyOnce(any(), any(), anyString(), anyString(), anyString());
    }

    @Test
    void testOrderNow_CreatesManualOrderFromShoppingList() {
        ShoppingItem item = listedButter();
        Offer butterOffer = offer(uuid(2), shop, butter, "Gold", "1", "6", 50);
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(shopping.findByStatuses(HOUSEHOLD_ID, LISTED_STATUSES)).thenReturn(List.of(item));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of());
        when(merchants.findAll()).thenReturn(List.of(shop));
        when(offers.findForProducts(List.of(BUTTER_ID))).thenReturn(List.of(butterOffer));
        decideAs(OrderStatus.AWAITING_APPROVAL);

        assertEquals(List.of(ORDER_ID), service.orderNow(OWNER, null, null));

        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(orders, times(1)).save(captor.capture());
        assertEquals(OrderOrigin.MANUAL, captor.getValue().getOrigin());
        assertEquals("On the list from Member.", captor.getValue().getLines().getFirst().getReason());
        assertEquals(ShoppingStatus.ORDERED, item.getStatus());
        assertEquals(ORDER_ID, item.getOrderId());
        verify(guard, times(1)).lock(HOUSEHOLD_ID);
        verify(journal, times(1)).audit(eq(HOUSEHOLD_ID), eq(OWNER.name()), eq("Order created"), anyString(),
                eq(ORDER_ID));
        verify(journal, never()).notify(any(), any(), anyString(), anyString(), any());
    }

    @Test
    void testOrderNow_OrdersOnlyFromTheChosenMerchant() {
        Merchant other = withId(shop(), uuid(2));
        policy.getAllowedMerchantIds().add(uuid(2));
        ShoppingItem item = listedButter();
        Offer butterOffer = offer(uuid(2), shop, butter, "Gold", "1", "6", 50);
        Offer dearMilk = offer(uuid(3), other, milk, "Meadow", "1", "9", 50);
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(shopping.findByStatuses(HOUSEHOLD_ID, LISTED_STATUSES)).thenReturn(List.of(item));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(lowMilk()));
        when(merchants.findAll()).thenReturn(List.of(shop, other));
        when(offers.findForProducts(any())).thenReturn(List.of(milkOffer, butterOffer, dearMilk));
        decideAs(OrderStatus.AWAITING_APPROVAL);

        assertEquals(List.of(ORDER_ID), service.orderNow(OWNER, null, uuid(2)));

        ArgumentCaptor<PurchaseOrder> captor = ArgumentCaptor.forClass(PurchaseOrder.class);
        verify(orders, times(1)).save(captor.capture());
        assertEquals(other, captor.getValue().getMerchant());
        assertEquals("Decided. Shop chosen by " + OWNER.name() + ".", captor.getValue().getDecisionNote());
        assertEquals(ShoppingStatus.ACCEPTED, item.getStatus());
        verify(journal, never()).notifyOnce(any(), any(), anyString(), anyString(), anyString());
    }

    @Test
    void testOrderNow_ThrowsWhenChosenMerchantIsNotAllowed() {
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(shopping.findByStatuses(HOUSEHOLD_ID, LISTED_STATUSES)).thenReturn(List.of(listedButter()));
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of());
        when(merchants.findAll()).thenReturn(List.of(shop, withId(shop(), uuid(2))));

        assertThatThrownBy(() -> service.orderNow(OWNER, null, uuid(2)))
                .hasMessage(ExceptionMessages.Shopping.merchantNotAllowed())
                .isExactlyInstanceOf(InvalidRequestException.class);
        verify(orders, never()).save(any());
    }

    @Test
    void testCompare_ReturnsEmptyWhenNothingIsNeeded() {
        when(shopping.findByStatuses(HOUSEHOLD_ID, LISTED_STATUSES)).thenReturn(List.of());
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of());

        assertTrue(service.compare(OWNER).isEmpty());
        verifyNoInteractions(policies, offers);
    }

    @Test
    void testCompare_ReturnsQuotesOfAllowedMerchants() {
        Merchant other = withId(shop(), uuid(2));
        when(shopping.findByStatuses(HOUSEHOLD_ID, LISTED_STATUSES)).thenReturn(List.of());
        when(stock.levels(HOUSEHOLD_ID)).thenReturn(List.of(lowMilk()));
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy));
        when(merchants.findAll()).thenReturn(List.of(shop, other));
        when(offers.findForProducts(List.of(MILK_ID))).thenReturn(List.of(milkOffer));

        List<Quote> quotes = service.compare(OWNER);

        assertThat(quotes).singleElement().satisfies(quote -> {
            assertEquals(shop, quote.merchant());
            assertThat(quote.total()).isEqualByComparingTo("9");
            assertTrue(quote.missing().isEmpty());
        });
    }
}
