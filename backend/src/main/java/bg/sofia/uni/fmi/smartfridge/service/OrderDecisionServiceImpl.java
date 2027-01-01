package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderCheck;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderOrigin;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.policy.AutonomyLevel;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.StockRuleRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderDecisionService;
import bg.sofia.uni.fmi.smartfridge.service.engine.OrderFacts;
import bg.sofia.uni.fmi.smartfridge.service.engine.RuleEngine;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;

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
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional
public class OrderDecisionServiceImpl implements OrderDecisionService {

    private static final Set<OrderStatus> PLACED =
            EnumSet.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED);

    private final RuleEngine engine;
    private final StockRuleRepository rules;
    private final PurchaseOrderRepository orders;
    private final Clock clock;

    public OrderDecisionServiceImpl(RuleEngine engine, StockRuleRepository rules, PurchaseOrderRepository orders, Clock clock) {
        this.engine = engine;
        this.rules = rules;
        this.orders = orders;
        this.clock = clock;
    }

    @Override
    public void decide(PurchaseOrder order, Policy policy) {
        List<RuleEngine.Result> results = engine.check(facts(order), policy);
        order.getChecks().clear();
        for (RuleEngine.Result result : results) {
            OrderCheck check = new OrderCheck();
            check.setCode(result.code());
            check.setPassed(result.passed());
            check.setMessage(TextUtils.limit(result.message(), 400));
            order.addCheck(check);
        }

        String blocker = blocker(order, policy, results);
        if (blocker == null) {
            int minutes = policy.getReviewWindowMinutes();
            order.setStatus(OrderStatus.SCHEDULED);
            order.setReviewUntil(clock.instant().plus(Duration.ofMinutes(minutes)));
            order.setDecisionNote("Level \"" + policy.getAutonomyLevel().label() + "\": all rules are satisfied"
                    + (policy.getAutonomyLevel() == AutonomyLevel.SEMI_AUTO
                    ? " and the total is at most " + TextUtils.money(policy.getSemiAutoLimit()) : "")
                    + ", so it proceeds without approval.");
        } else {
            order.setStatus(OrderStatus.AWAITING_APPROVAL);
            order.setReviewUntil(null);
            order.setDecisionNote(TextUtils.limit(blocker, 400));
        }
    }

    @Override
    public BigDecimal spentToday(UUID householdId) {
        return spentSince(householdId, LocalDate.now(clock).atStartOfDay(clock.getZone()).toInstant());
    }

    @Override
    public BigDecimal spentThisMonth(UUID householdId) {
        return spentSince(householdId, LocalDate.now(clock).withDayOfMonth(1).atStartOfDay(clock.getZone()).toInstant());
    }

    private BigDecimal spentSince(UUID householdId, Instant since) {
        return orders.findPlacedSince(householdId, since, PLACED).stream().map(OrderDecisionService::netCost)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String blocker(PurchaseOrder order, Policy policy, List<RuleEngine.Result> results) {
        if (order.getOrigin() == OrderOrigin.MANUAL) {
            return "Created by a person. Paid after approval.";
        }
        if (policy.getAutonomyLevel() == AutonomyLevel.MANUAL) {
            return "Level \"Manual\": every order waits for approval.";
        }
        String failed = results.stream().filter(result -> !result.passed()).map(RuleEngine.Result::message)
                .collect(Collectors.joining(" "));
        if (!failed.isEmpty()) {
            return failed;
        }
        if (policy.getAutonomyLevel() == AutonomyLevel.SEMI_AUTO
                && order.getTotal().compareTo(policy.getSemiAutoLimit()) > 0) {
            return "Level \"Semi-automatic\": the total is over " + TextUtils.money(policy.getSemiAutoLimit())
                    + ", so it waits for approval.";
        }
        return null;
    }

    private OrderFacts facts(PurchaseOrder order) {
        UUID householdId = order.getHouseholdId();
        Map<UUID, StockRule> ruleByProduct = rules.findByHousehold(householdId).stream()
                .collect(Collectors.toMap(rule -> rule.getProduct().getId(), Function.identity()));
        List<PurchaseOrder> placed = orders.findPlacedSince(householdId,
                clock.instant().minus(Duration.ofDays(90)), PLACED).stream()
                .filter(other -> !other.getId().equals(order.getId()))
                .sorted(Comparator.comparing(PurchaseOrder::getPlacedAt).reversed())
                .toList();
        Instant dayAgo = clock.instant().minus(Duration.ofDays(1));

        List<OrderFacts.Line> lines = order.getLines().stream().map(line -> {
            UUID productId = line.getProduct().getId();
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
