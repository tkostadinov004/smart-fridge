package bg.smartfridge.service;

import bg.smartfridge.domain.AutonomyLevel;
import bg.smartfridge.domain.OrderCheck;
import bg.smartfridge.domain.OrderLine;
import bg.smartfridge.domain.OrderOrigin;
import bg.smartfridge.domain.OrderStatus;
import bg.smartfridge.domain.Policy;
import bg.smartfridge.domain.PurchaseOrder;
import bg.smartfridge.domain.StockRule;
import bg.smartfridge.repo.PurchaseOrderRepository;
import bg.smartfridge.repo.StockRuleRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Решава дали поръчка тръгва сама или чака одобрение, и записва защо. */
@Service
@Transactional
public class OrderDecider {

    private static final Set<OrderStatus> PLACED =
            EnumSet.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED);

    private final RuleEngine engine;
    private final StockRuleRepository rules;
    private final PurchaseOrderRepository orders;
    private final Clock clock;

    public OrderDecider(RuleEngine engine, StockRuleRepository rules, PurchaseOrderRepository orders, Clock clock) {
        this.engine = engine;
        this.rules = rules;
        this.orders = orders;
        this.clock = clock;
    }

    /** Изчислява наново проверките и задава статуса AWAITING_APPROVAL или SCHEDULED. */
    public void decide(PurchaseOrder order, Policy policy) {
        List<RuleEngine.Result> results = engine.check(facts(order), policy);
        order.getChecks().clear();
        for (RuleEngine.Result result : results) {
            OrderCheck check = new OrderCheck();
            check.setCode(result.code());
            check.setPassed(result.passed());
            check.setMessage(Texts.limit(result.message(), 400));
            order.addCheck(check);
        }

        String blocker = blocker(order, policy, results);
        if (blocker == null) {
            int minutes = policy.getReviewWindowMinutes();
            order.setStatus(OrderStatus.SCHEDULED);
            order.setReviewUntil(clock.instant().plus(Duration.ofMinutes(minutes)));
            order.setDecisionNote("Ниво „" + policy.getAutonomyLevel().label() + "“: всички правила са спазени"
                    + (policy.getAutonomyLevel() == AutonomyLevel.SEMI_AUTO
                    ? " и сумата е до " + Texts.money(policy.getSemiAutoLimit()) : "")
                    + ", затова тръгва без одобрение.");
        } else {
            order.setStatus(OrderStatus.AWAITING_APPROVAL);
            order.setReviewUntil(null);
            order.setDecisionNote(Texts.limit(blocker, 400));
        }
    }

    /** Похарчено и блокирано от началото на деня. */
    public BigDecimal spentToday(Long householdId) {
        return spentSince(householdId, LocalDate.now(clock).atStartOfDay(clock.getZone()).toInstant());
    }

    /** Похарчено и блокирано от началото на месеца. */
    public BigDecimal spentThisMonth(Long householdId) {
        return spentSince(householdId, LocalDate.now(clock).withDayOfMonth(1).atStartOfDay(clock.getZone()).toInstant());
    }

    private BigDecimal spentSince(Long householdId, Instant since) {
        return orders.findPlacedSince(householdId, since, PLACED).stream().map(OrderDecider::netCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Колко струва поръчката на бюджета: таксуваното без върнатото, а преди доставка блокираната сума. */
    public static BigDecimal netCost(PurchaseOrder order) {
        BigDecimal cost = order.getStatus() == OrderStatus.DELIVERED ? order.getChargedTotal() : order.getTotal();
        return cost.subtract(order.getRefundedTotal());
    }

    /** Причината поръчката да чака човек, или null, ако може да тръгне сама. */
    private static String blocker(PurchaseOrder order, Policy policy, List<RuleEngine.Result> results) {
        if (order.getOrigin() == OrderOrigin.MANUAL) {
            return "Създадена от човек. Плаща се след одобрение.";
        }
        if (policy.getAutonomyLevel() == AutonomyLevel.MANUAL) {
            return "Ниво „Ръчно“: всяка поръчка чака одобрение.";
        }
        String failed = results.stream().filter(result -> !result.passed()).map(RuleEngine.Result::message)
                .collect(Collectors.joining(" "));
        if (!failed.isEmpty()) {
            return failed;
        }
        if (policy.getAutonomyLevel() == AutonomyLevel.SEMI_AUTO
                && order.getTotal().compareTo(policy.getSemiAutoLimit()) > 0) {
            return "Ниво „Полуавтоматично“: сумата е над " + Texts.money(policy.getSemiAutoLimit())
                    + ", затова чака одобрение.";
        }
        return null;
    }

    private OrderFacts facts(PurchaseOrder order) {
        Long householdId = order.getHouseholdId();
        Map<Long, StockRule> ruleByProduct = rules.findByHousehold(householdId).stream()
                .collect(Collectors.toMap(rule -> rule.getProduct().getId(), Function.identity()));
        List<PurchaseOrder> placed = orders.findPlacedSince(householdId,
                clock.instant().minus(Duration.ofDays(90)), PLACED).stream()
                .filter(other -> !other.getId().equals(order.getId()))
                .sorted(Comparator.comparing(PurchaseOrder::getPlacedAt).reversed())
                .toList();
        Instant dayAgo = clock.instant().minus(Duration.ofDays(1));

        List<OrderFacts.Line> lines = order.getLines().stream().map(line -> {
            Long productId = line.getProduct().getId();
            StockRule rule = ruleByProduct.get(productId);
            BigDecimal lastPrice = placed.stream().flatMap(other -> other.getLines().stream())
                    .filter(other -> other.getProduct().getId().equals(productId))
                    .map(OrderLine::unitPrice).findFirst().orElse(null);
            int lastDay = (int) placed.stream().filter(other -> other.getPlacedAt().isAfter(dayAgo))
                    .filter(other -> other.getLines().stream()
                            .anyMatch(otherLine -> otherLine.getProduct().getId().equals(productId)))
                    .count();
            return new OrderFacts.Line(line.getProduct().getName(), line.getProduct().getCategory(),
                    line.getProduct().isAgeRestricted(), line.getProduct().allergenSet(), line.getProduct().getUnit(),
                    line.unitPrice(), rule == null ? null : rule.getMaxUnitPrice(), lastPrice, lastDay);
        }).toList();

        return new OrderFacts(order.getOrigin() == OrderOrigin.AUTO, order.getMerchant().getId(),
                order.getMerchant().getName(), order.getTotal(), lines, spentToday(householdId),
                spentThisMonth(householdId), placed.stream().limit(10).map(PurchaseOrder::getTotal).toList());
    }
}
