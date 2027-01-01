package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.model.fridge.RefillMode;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.order.CheckCode;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderCheck;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderOrigin;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.policy.AutonomyLevel;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.StockRuleRepository;
import bg.sofia.uni.fmi.smartfridge.service.engine.OrderFacts;
import bg.sofia.uni.fmi.smartfridge.service.engine.RuleEngine;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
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
import static bg.sofia.uni.fmi.smartfridge.TestData.stockRule;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class OrderDecisionServiceImplTests {
    private static final Set<OrderStatus> PLACED = EnumSet.of(OrderStatus.PAID, OrderStatus.SHIPPED, OrderStatus.DELIVERED);
    private static final Instant START_OF_TODAY = Instant.parse("2026-03-14T22:00:00Z");
    private static final Instant START_OF_MONTH = Instant.parse("2026-02-28T22:00:00Z");
    private static final RuleEngine.Result PASSED = new RuleEngine.Result(CheckCode.MERCHANT, true, "Allowed merchant.");

    @Mock
    private RuleEngine engine;
    @Mock
    private StockRuleRepository rules;
    @Mock
    private PurchaseOrderRepository orders;

    private OrderDecisionServiceImpl service;

    private Merchant shop;
    private Product milk;
    private PurchaseOrder order;
    private Policy policy;

    @BeforeEach
    void setUp() {
        service = new OrderDecisionServiceImpl(engine, rules, orders, CLOCK);
        shop = shop();
        milk = milk();
        order = order(ORDER_ID, shop, OrderStatus.AWAITING_APPROVAL, orderLine(uuid(1), offer(uuid(1), shop, milk, "A", "1", "2", 10), 2));
        policy = policy();
    }

    @Test
    void testDecide_SchedulesAutonomousOrderWhenAllChecksPass() {
        checksReturn(PASSED);

        service.decide(order, policy);

        assertEquals(OrderStatus.SCHEDULED, order.getStatus());
        assertEquals(NOW.plus(Duration.ofMinutes(policy.getReviewWindowMinutes())), order.getReviewUntil());
        assertEquals("Level \"Autonomous\": all rules are satisfied, so it proceeds without approval.",
                order.getDecisionNote());
    }

    @Test
    void testDecide_StoresCheckResultsReplacingOldOnes() {
        OrderCheck old = new OrderCheck();
        old.setCode(CheckCode.ANOMALY);
        order.addCheck(old);
        checksReturn(PASSED, new RuleEngine.Result(CheckCode.ORDER_LIMIT, false, "x".repeat(500)));

        service.decide(order, policy);

        assertEquals(2, order.getChecks().size());
        assertEquals(CheckCode.MERCHANT, order.getChecks().get(0).getCode());
        assertTrue(order.getChecks().get(0).isPassed());
        assertEquals(CheckCode.ORDER_LIMIT, order.getChecks().get(1).getCode());
        assertFalse(order.getChecks().get(1).isPassed());
        assertEquals(400, order.getChecks().get(1).getMessage().length());
    }

    @Test
    void testDecide_SchedulesSemiAutomaticOrderWithinLimit() {
        policy.setAutonomyLevel(AutonomyLevel.SEMI_AUTO);
        checksReturn(PASSED);

        service.decide(order, policy);

        assertEquals(OrderStatus.SCHEDULED, order.getStatus());
        assertEquals("Level \"Semi-automatic\": all rules are satisfied and the total is at most 30,00 €, "
                + "so it proceeds without approval.", order.getDecisionNote());
    }

    @Test
    void testDecide_SemiAutomaticOrderOverLimitWaits() {
        policy.setAutonomyLevel(AutonomyLevel.SEMI_AUTO);
        order.setTotal(new BigDecimal("30.01"));
        checksReturn(PASSED);

        service.decide(order, policy);

        assertEquals(OrderStatus.AWAITING_APPROVAL, order.getStatus());
        assertEquals("Level \"Semi-automatic\": the total is over 30,00 €, so it waits for approval.",
                order.getDecisionNote());
    }

    @Test
    void testDecide_ManualOrderWaits() {
        order.setOrigin(OrderOrigin.MANUAL);
        order.setStatus(OrderStatus.SCHEDULED);
        order.setReviewUntil(NOW);
        checksReturn(PASSED);

        service.decide(order, policy);

        assertEquals(OrderStatus.AWAITING_APPROVAL, order.getStatus());
        assertNull(order.getReviewUntil());
        assertEquals("Created by a person. Paid after approval.", order.getDecisionNote());
    }

    @Test
    void testDecide_ManualLevelWaits() {
        policy.setAutonomyLevel(AutonomyLevel.MANUAL);
        checksReturn(PASSED);

        service.decide(order, policy);

        assertEquals(OrderStatus.AWAITING_APPROVAL, order.getStatus());
        assertEquals("Level \"Manual\": every order waits for approval.", order.getDecisionNote());
    }

    @Test
    void testDecide_ExplainsFailedChecks() {
        checksReturn(PASSED,
                new RuleEngine.Result(CheckCode.ORDER_LIMIT, false, "Over the order limit."),
                new RuleEngine.Result(CheckCode.DAILY_BUDGET, false, "Over the daily budget."));

        service.decide(order, policy);

        assertEquals(OrderStatus.AWAITING_APPROVAL, order.getStatus());
        assertEquals("Over the order limit. Over the daily budget.", order.getDecisionNote());
    }

    @Test
    void testDecide_PassesOrderFactsToRuleEngine() {
        StockRule rule = stockRule(milk, "1", RefillMode.UP_TO, "3");
        rule.setMaxUnitPrice(new BigDecimal("2.5"));
        PurchaseOrder lastWeek = placed(uuid(40), OrderStatus.DELIVERED, Duration.ofDays(3),
                orderLine(uuid(3), offer(uuid(3), shop, butter(), "B", "1", "20", 10), 1));
        lastWeek.setChargedTotal(new BigDecimal("20"));
        PurchaseOrder earlierToday = placed(uuid(50), OrderStatus.PAID, Duration.ofHours(2),
                orderLine(uuid(2), offer(uuid(2), shop, milk, "A", "1", "1.8", 10), 5));
        when(rules.findByHousehold(HOUSEHOLD_ID)).thenReturn(List.of(rule));
        when(orders.findPlacedSince(eq(HOUSEHOLD_ID), any(), eq(PLACED))).thenReturn(List.of(lastWeek, order, earlierToday));
        when(engine.check(any(), eq(policy))).thenReturn(List.of(PASSED));

        service.decide(order, policy);

        ArgumentCaptor<OrderFacts> captor = ArgumentCaptor.forClass(OrderFacts.class);
        verify(engine, times(1)).check(captor.capture(), eq(policy));
        OrderFacts facts = captor.getValue();
        assertTrue(facts.automatic());
        assertEquals(shop.getId(), facts.merchantId());
        assertEquals("Shop", facts.merchantName());
        assertThat(facts.total()).isEqualByComparingTo("4");
        assertEquals(2, facts.previousTotals().size());
        assertThat(facts.previousTotals().get(0)).isEqualByComparingTo("9");
        assertThat(facts.previousTotals().get(1)).isEqualByComparingTo("20");

        OrderFacts.Line line = facts.lines().get(0);
        assertEquals("Milk", line.product());
        assertThat(line.unitPrice()).isEqualByComparingTo("2");
        assertThat(line.maxUnitPrice()).isEqualByComparingTo("2.5");
        assertThat(line.lastUnitPrice()).isEqualByComparingTo("1.8");
        assertEquals(1, line.ordersLastDay());
    }

    @Test
    void testSpentToday_SumsNetCostSinceStartOfDay() {
        PurchaseOrder delivered = order(uuid(1), shop, OrderStatus.DELIVERED);
        delivered.setTotal(new BigDecimal("10"));
        delivered.setChargedTotal(new BigDecimal("8"));
        delivered.setRefundedTotal(BigDecimal.ONE);
        PurchaseOrder paid = order(uuid(2), shop, OrderStatus.PAID);
        paid.setTotal(new BigDecimal("5"));
        when(orders.findPlacedSince(HOUSEHOLD_ID, START_OF_TODAY, PLACED)).thenReturn(List.of(delivered, paid));

        assertThat(service.spentToday(HOUSEHOLD_ID)).isEqualByComparingTo("12");
    }

    @Test
    void testSpentThisMonth_SumsNetCostSinceStartOfMonth() {
        PurchaseOrder paid = order(uuid(2), shop, OrderStatus.SHIPPED);
        paid.setTotal(new BigDecimal("5"));
        when(orders.findPlacedSince(HOUSEHOLD_ID, START_OF_MONTH, PLACED)).thenReturn(List.of(paid));

        assertThat(service.spentThisMonth(HOUSEHOLD_ID)).isEqualByComparingTo("5");
    }

    private void checksReturn(RuleEngine.Result... results) {
        when(rules.findByHousehold(HOUSEHOLD_ID)).thenReturn(List.of());
        when(orders.findPlacedSince(eq(HOUSEHOLD_ID), any(), eq(PLACED))).thenReturn(List.of());
        when(engine.check(any(), eq(policy))).thenReturn(List.of(results));
    }

    private PurchaseOrder placed(UUID id, OrderStatus status, Duration ago, OrderLine line) {
        PurchaseOrder placed = order(id, shop, status, line);
        placed.setPlacedAt(NOW.minus(ago));
        return placed;
    }
}
