package bg.smartfridge.service;

import bg.smartfridge.domain.Notification;
import bg.smartfridge.domain.OrderLine;
import bg.smartfridge.domain.OrderStatus;
import bg.smartfridge.domain.Payment;
import bg.smartfridge.domain.Policy;
import bg.smartfridge.domain.PurchaseOrder;
import bg.smartfridge.domain.Wallet;
import bg.smartfridge.repo.AuditEntryRepository;
import bg.smartfridge.repo.NotificationRepository;
import bg.smartfridge.repo.PaymentRepository;
import bg.smartfridge.repo.PolicyRepository;
import bg.smartfridge.repo.PurchaseOrderRepository;
import bg.smartfridge.repo.WalletRepository;
import bg.smartfridge.web.Views;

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

/** Разходи, известия и журнал. */
@Service
@Transactional(readOnly = true)
public class ReportService {

    private static final int MONTHS = 6;

    private final WalletRepository wallets;
    private final PolicyRepository policies;
    private final PurchaseOrderRepository orders;
    private final PaymentRepository payments;
    private final NotificationRepository notifications;
    private final AuditEntryRepository audit;
    private final OrderDecider decider;
    private final Clock clock;

    public ReportService(WalletRepository wallets, PolicyRepository policies, PurchaseOrderRepository orders,
                         PaymentRepository payments, NotificationRepository notifications, AuditEntryRepository audit,
                         OrderDecider decider, Clock clock) {
        this.wallets = wallets;
        this.policies = policies;
        this.orders = orders;
        this.payments = payments;
        this.notifications = notifications;
        this.audit = audit;
        this.decider = decider;
        this.clock = clock;
    }

    public Views.MoneyView money(Long householdId) {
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
            byMonth.merge(month, OrderDecider.netCost(order), BigDecimal::add);
            if (month.equals(current)) {
                addCategories(byCategory, order);
            }
        }
        return new Views.MoneyView(
                new Views.WalletView(wallet.getBalance(), wallet.getHeld(), wallet.available()),
                decider.spentToday(householdId), policy.getDailyBudget(),
                decider.spentThisMonth(householdId), policy.getMonthlyBudget(),
                byCategory.entrySet().stream().filter(entry -> entry.getValue().signum() > 0)
                        .sorted(Map.Entry.<String, BigDecimal>comparingByValue(Comparator.reverseOrder()))
                        .map(entry -> new Views.CategorySpend(entry.getKey(), entry.getValue())).toList(),
                byMonth.entrySet().stream().map(entry -> new Views.MonthSpend(entry.getKey().toString(), entry.getValue())).toList(),
                payments.findTop100ByHouseholdIdOrderByIdDesc(householdId).stream().map(ReportService::paymentView).toList());
    }

    public List<Views.NotificationView> notifications(Long householdId) {
        return notifications.findTop60ByHouseholdIdOrderByIdDesc(householdId).stream()
                .map(item -> new Views.NotificationView(item.getId(), item.getType(), item.getTitle(), item.getBody(),
                        item.getOrderId(), item.getCreatedAt(), item.getReadAt() != null)).toList();
    }

    @Transactional
    public void markAllRead(Long householdId) {
        for (Notification item : notifications.findByHouseholdIdAndReadAtIsNull(householdId)) {
            item.setReadAt(clock.instant());
        }
    }

    public List<Views.AuditView> audit(Long householdId) {
        return audit.findTop200ByHouseholdIdOrderByIdDesc(householdId).stream()
                .map(entry -> new Views.AuditView(entry.getId(), entry.getActor(), entry.getAction(), entry.getDetail(),
                        entry.getOrderId(), entry.getOccurredAt())).toList();
    }

    public static Views.PaymentView paymentView(Payment payment) {
        return new Views.PaymentView(payment.getId(), payment.getOrderId(), payment.getOperation(), payment.getMethod(),
                payment.getAmount(), payment.isSucceeded(), payment.getMessage(), payment.getOccurredAt());
    }

    private static void addCategories(Map<String, BigDecimal> byCategory, PurchaseOrder order) {
        boolean delivered = order.getStatus() == OrderStatus.DELIVERED;
        for (OrderLine line : order.getLines()) {
            int packs = (delivered ? line.getDeliveredPacks() : line.getPacks()) - line.getRefundedPacks();
            byCategory.merge(line.getProduct().getCategory().label(),
                    line.getPackPrice().multiply(BigDecimal.valueOf(packs)), BigDecimal::add);
        }
        if (!delivered || order.getChargedTotal().signum() > 0) {
            byCategory.merge("Доставка", order.getDeliveryFee(), BigDecimal::add);
        }
    }
}
