package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.output.journal.AuditEntryDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.journal.NotificationDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.CategorySpendDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.MoneyOverviewDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.MonthSpendDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.PaymentDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.WalletDTO;
import bg.sofia.uni.fmi.smartfridge.exception.journal.NotificationNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.journal.Notification;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.payment.Wallet;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.repository.AuditEntryRepository;
import bg.sofia.uni.fmi.smartfridge.repository.NotificationRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PaymentRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PolicyRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.WalletRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderDecisionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReportService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class ReportServiceImpl implements ReportService {

    private static final int MONTHS = 6;

    private final WalletRepository wallets;
    private final PolicyRepository policies;
    private final PurchaseOrderRepository orders;
    private final PaymentRepository payments;
    private final NotificationRepository notifications;
    private final AuditEntryRepository audit;
    private final OrderDecisionService decider;
    private final Clock clock;

    public ReportServiceImpl(WalletRepository wallets, PolicyRepository policies, PurchaseOrderRepository orders,
                             PaymentRepository payments, NotificationRepository notifications, AuditEntryRepository audit,
                             OrderDecisionService decider, Clock clock) {
        this.wallets = wallets;
        this.policies = policies;
        this.orders = orders;
        this.payments = payments;
        this.notifications = notifications;
        this.audit = audit;
        this.decider = decider;
        this.clock = clock;
    }

    @Override
    public MoneyOverviewDTO money(UUID householdId) {
        Wallet wallet = wallets.findByHouseholdId(householdId).orElseThrow();
        Policy policy = policies.findByHouseholdId(householdId).orElseThrow();
        YearMonth current = YearMonth.now(clock);

        Map<YearMonth, BigDecimal> byMonth = new TreeMap<>();
        for (int i = MONTHS - 1; i >= 0; i--) {
            byMonth.put(current.minusMonths(i), BigDecimal.ZERO);
        }
        Map<String, BigDecimal> byCategory = new HashMap<>();
        for (PurchaseOrder order : orders.findPlacedSince(householdId,
                current.minusMonths(MONTHS - 1).atDay(1).atStartOfDay(clock.getZone()).toInstant(),
                EnumSet.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED))) {
            YearMonth month = YearMonth.from(order.getPlacedAt().atZone(clock.getZone()));
            byMonth.merge(month, OrderDecisionService.netCost(order), BigDecimal::add);
            if (month.equals(current)) {
                addCategories(byCategory, order);
            }
        }
        return new MoneyOverviewDTO(
                WalletDTO.from(wallet),
                decider.spentToday(householdId), policy.getDailyBudget(),
                decider.spentThisMonth(householdId), policy.getMonthlyBudget(),
                byCategory.entrySet().stream().filter(entry -> entry.getValue().signum() > 0)
                        .sorted(Map.Entry.<String, BigDecimal>comparingByValue(Comparator.reverseOrder()))
                        .map(entry -> new CategorySpendDTO(entry.getKey(), entry.getValue())).toList(),
                byMonth.entrySet().stream().map(entry -> new MonthSpendDTO(entry.getKey().toString(), entry.getValue())).toList(),
                payments.findTop100ByHouseholdIdOrderByIdDesc(householdId).stream().map(PaymentDetailsDTO::from).toList());
    }

    @Override
    public List<NotificationDTO> notifications(UUID householdId) {
        return notifications.findTop60ByHouseholdIdAndDismissedAtIsNullOrderByIdDesc(householdId).stream()
                .map(NotificationDTO::from).toList();
    }

    @Transactional
    @Override
    public void markAllRead(UUID householdId) {
        for (Notification item : notifications.findByHouseholdIdAndReadAtIsNull(householdId)) {
            item.setReadAt(clock.instant());
        }
    }

    @Transactional
    @Override
    public void markRead(UUID householdId, UUID notificationId) {
        Notification item = find(householdId, notificationId);
        if (item.getReadAt() == null) {
            item.setReadAt(clock.instant());
        }
    }

    @Transactional
    @Override
    public void dismiss(UUID householdId, UUID notificationId) {
        find(householdId, notificationId).setDismissedAt(clock.instant());
    }

    private Notification find(UUID householdId, UUID notificationId) {
        return notifications.findByIdAndHouseholdId(notificationId, householdId).orElseThrow(
                () -> new NotificationNotFoundException(ExceptionMessages.Notification.notificationNotFound()));
    }

    @Override
    public List<AuditEntryDTO> audit(UUID householdId) {
        return audit.findTop200ByHouseholdIdOrderByIdDesc(householdId).stream()
                .map(AuditEntryDTO::from).toList();
    }

    private static void addCategories(Map<String, BigDecimal> byCategory, PurchaseOrder order) {
        boolean delivered = order.getStatus() == OrderStatus.DELIVERED;
        for (OrderLine line : order.getLines()) {
            int packs = (delivered ? line.getDeliveredPacks() : line.getPacks()) - line.getRefundedPacks();
            byCategory.merge(line.getProduct().getCategory().label(),
                    line.getPackPrice().multiply(BigDecimal.valueOf(packs)), BigDecimal::add);
        }
        if (!delivered || order.getChargedTotal().signum() > 0) {
            byCategory.merge("Delivery", order.getDeliveryFee(), BigDecimal::add);
        }
    }
}
