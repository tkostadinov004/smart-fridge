package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.output.journal.AuditEntryDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.journal.NotificationDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.MoneyOverviewDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.MonthSpendDTO;
import bg.sofia.uni.fmi.smartfridge.exception.journal.NotificationNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.journal.AuditEntry;
import bg.sofia.uni.fmi.smartfridge.model.journal.Notification;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.repository.AuditEntryRepository;
import bg.sofia.uni.fmi.smartfridge.repository.NotificationRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PaymentRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PolicyRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.WalletRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderDecisionService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.butter;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.offer;
import static bg.sofia.uni.fmi.smartfridge.TestData.order;
import static bg.sofia.uni.fmi.smartfridge.TestData.orderLine;
import static bg.sofia.uni.fmi.smartfridge.TestData.policy;
import static bg.sofia.uni.fmi.smartfridge.TestData.shop;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static bg.sofia.uni.fmi.smartfridge.TestData.wallet;
import static bg.sofia.uni.fmi.smartfridge.TestData.withId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ReportServiceImplTests {
    private static final Set<OrderStatus> PLACED = EnumSet.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED);
    private static final Instant SIX_MONTHS_AGO = Instant.parse("2025-09-30T21:00:00Z");

    @Mock
    private WalletRepository wallets;
    @Mock
    private PolicyRepository policies;
    @Mock
    private PurchaseOrderRepository orders;
    @Mock
    private PaymentRepository payments;
    @Mock
    private NotificationRepository notifications;
    @Mock
    private AuditEntryRepository audit;
    @Mock
    private OrderDecisionService decider;

    private ReportServiceImpl service;

    private Merchant shop;

    @BeforeEach
    void setUp() {
        service = new ReportServiceImpl(wallets, policies, orders, payments, notifications, audit, decider, CLOCK);
        shop = shop();
    }

    @Test
    void testMoney_SumsSpendingByMonthAndCategory() {
        PurchaseOrder thisMonth = placed(ORDER_ID, OrderStatus.PAID, NOW.minus(Duration.ofHours(1)),
                orderLine(uuid(1), offer(uuid(1), shop, milk(), "A", "1", "2", 10), 2));
        thisMonth.setDeliveryFee(new BigDecimal("3"));
        thisMonth.setTotal(new BigDecimal("7"));
        PurchaseOrder february = placed(uuid(50), OrderStatus.DELIVERED, Instant.parse("2026-02-10T10:00:00Z"),
                orderLine(uuid(2), offer(uuid(2), shop, butter(), "B", "1", "5", 10), 2));
        february.setChargedTotal(new BigDecimal("10"));
        february.setRefundedTotal(new BigDecimal("4"));
        mockOverview(List.of(february, thisMonth));

        MoneyOverviewDTO result = service.money(HOUSEHOLD_ID);

        assertThat(result.wallet().available()).isEqualByComparingTo("40");
        assertThat(result.spentToday()).isEqualByComparingTo("7");
        assertThat(result.dailyBudget()).isEqualByComparingTo("100");
        assertThat(result.spentThisMonth()).isEqualByComparingTo("7");
        assertThat(result.monthlyBudget()).isEqualByComparingTo("400");

        assertEquals(List.of("2025-10", "2025-11", "2025-12", "2026-01", "2026-02", "2026-03"),
                result.byMonth().stream().map(MonthSpendDTO::month).toList());
        assertThat(result.byMonth().get(3).amount()).isEqualByComparingTo("0");
        assertThat(result.byMonth().get(4).amount()).isEqualByComparingTo("6");
        assertThat(result.byMonth().get(5).amount()).isEqualByComparingTo("7");

        assertEquals(2, result.byCategory().size());
        assertEquals("Dairy", result.byCategory().get(0).category());
        assertThat(result.byCategory().get(0).amount()).isEqualByComparingTo("4");
        assertEquals("Delivery", result.byCategory().get(1).category());
        assertThat(result.byCategory().get(1).amount()).isEqualByComparingTo("3");
        assertTrue(result.payments().isEmpty());
    }

    @Test
    void testMoney_CountsOnlyKeptPacksOfDeliveredOrders() {
        OrderLine line = orderLine(uuid(1), offer(uuid(1), shop, milk(), "A", "1", "2", 10), 3);
        line.setDeliveredPacks(2);
        line.setRefundedPacks(2);
        PurchaseOrder delivered = placed(ORDER_ID, OrderStatus.DELIVERED, NOW.minus(Duration.ofDays(1)), line);
        delivered.setDeliveryFee(new BigDecimal("3"));
        mockOverview(List.of(delivered));

        MoneyOverviewDTO result = service.money(HOUSEHOLD_ID);

        assertTrue(result.byCategory().isEmpty());
    }

    @Test
    void testNotifications_MapsLatestNotifications() {
        Notification notification = new Notification();
        notification.setTitle("Title");
        notification.setReadAt(NOW);
        when(notifications.findTop60ByHouseholdIdAndDismissedAtIsNullOrderByIdDesc(HOUSEHOLD_ID)).thenReturn(List.of(withId(notification, uuid(1))));

        List<NotificationDTO> result = service.notifications(HOUSEHOLD_ID);

        assertEquals(List.of(NotificationDTO.from(notification)), result);
    }

    @Test
    void testMarkAllRead_MarksUnreadNotifications() {
        Notification first = new Notification();
        Notification second = new Notification();
        when(notifications.findByHouseholdIdAndReadAtIsNull(HOUSEHOLD_ID)).thenReturn(List.of(first, second));

        service.markAllRead(HOUSEHOLD_ID);

        assertEquals(NOW, first.getReadAt());
        assertEquals(NOW, second.getReadAt());
    }

    @Test
    void testMarkRead_MarksOnlyThatNotification() {
        Notification notification = new Notification();
        when(notifications.findByIdAndHouseholdId(uuid(1), HOUSEHOLD_ID)).thenReturn(Optional.of(notification));

        service.markRead(HOUSEHOLD_ID, uuid(1));

        assertEquals(NOW, notification.getReadAt());
    }

    @Test
    void testDismiss_HidesNotification() {
        Notification notification = new Notification();
        when(notifications.findByIdAndHouseholdId(uuid(1), HOUSEHOLD_ID)).thenReturn(Optional.of(notification));

        service.dismiss(HOUSEHOLD_ID, uuid(1));

        assertEquals(NOW, notification.getDismissedAt());
    }

    @Test
    void testDismiss_ThrowsOnUnknownNotification() {
        when(notifications.findByIdAndHouseholdId(uuid(1), HOUSEHOLD_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.dismiss(HOUSEHOLD_ID, uuid(1)))
                .hasMessage(ExceptionMessages.Notification.notificationNotFound())
                .isExactlyInstanceOf(NotificationNotFoundException.class);
    }

    @Test
    void testAudit_MapsLatestEntries() {
        AuditEntry entry = new AuditEntry();
        entry.setActor("Owner");
        entry.setAction("Refund");
        when(audit.findTop200ByHouseholdIdOrderByIdDesc(HOUSEHOLD_ID)).thenReturn(List.of(entry));

        List<AuditEntryDTO> result = service.audit(HOUSEHOLD_ID);

        assertEquals(List.of(AuditEntryDTO.from(entry)), result);
    }

    private void mockOverview(List<PurchaseOrder> placed) {
        when(wallets.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(wallet("50", "10")));
        when(policies.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(policy()));
        when(orders.findPlacedSince(HOUSEHOLD_ID, SIX_MONTHS_AGO, PLACED)).thenReturn(placed);
        when(decider.spentToday(HOUSEHOLD_ID)).thenReturn(new BigDecimal("7"));
        when(decider.spentThisMonth(HOUSEHOLD_ID)).thenReturn(new BigDecimal("7"));
        when(payments.findTop100ByHouseholdIdOrderByIdDesc(HOUSEHOLD_ID)).thenReturn(List.of());
    }

    private PurchaseOrder placed(UUID id, OrderStatus status, Instant placedAt, OrderLine line) {
        PurchaseOrder order = order(id, shop, status, line);
        order.setPlacedAt(placedAt);
        return order;
    }
}
