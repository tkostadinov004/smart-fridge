package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeEvent;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;
import bg.sofia.uni.fmi.smartfridge.model.fridge.StockRule;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.repository.FridgeEventRepository;
import bg.sofia.uni.fmi.smartfridge.repository.FridgeItemRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.repository.StockRuleRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.StockService;
import bg.sofia.uni.fmi.smartfridge.service.engine.StockLevel;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class StockServiceImpl implements StockService {

    private static final int HISTORY_DAYS = 28;

    private final FridgeItemRepository items;
    private final FridgeEventRepository events;
    private final StockRuleRepository rules;
    private final PurchaseOrderRepository orders;
    private final Clock clock;

    public StockServiceImpl(FridgeItemRepository items, FridgeEventRepository events, StockRuleRepository rules,
                            PurchaseOrderRepository orders, Clock clock) {
        this.items = items;
        this.events = events;
        this.rules = rules;
        this.orders = orders;
        this.clock = clock;
    }

    @Override
    public List<StockLevel> levels(UUID householdId) {
        return levels(householdId, Set.of());
    }

    @Override
    public List<StockLevel> levels(UUID householdId, Collection<UUID> ignoredOrderIds) {
        Map<UUID, Product> products = new TreeMap<>();
        Map<UUID, List<FridgeItem>> batches = new HashMap<>();
        for (FridgeItem item : items.findByHousehold(householdId)) {
            products.put(item.getProduct().getId(), item.getProduct());
            batches.computeIfAbsent(item.getProduct().getId(), id -> new ArrayList<>()).add(item);
        }
        Map<UUID, StockRule> ruleByProduct = new HashMap<>();
        for (StockRule rule : rules.findByHousehold(householdId)) {
            products.put(rule.getProduct().getId(), rule.getProduct());
            ruleByProduct.put(rule.getProduct().getId(), rule);
        }
        Map<UUID, BigDecimal> onOrder = new HashMap<>();
        for (PurchaseOrder order : orders.findByStatuses(householdId, OrderStatus.OPEN)) {
            if (!ignoredOrderIds.contains(order.getId())) {
                for (OrderLine line : order.getLines()) {
                    onOrder.merge(line.getProduct().getId(), line.quantity(), BigDecimal::add);
                }
            }
        }
        Map<UUID, BigDecimal> dailyUse = dailyUse(householdId);

        List<StockLevel> result = new ArrayList<>();
        products.forEach((id, product) -> {
            List<FridgeItem> productBatches = batches.getOrDefault(id, new ArrayList<>());
            productBatches.sort(Comparator.comparing(FridgeItem::getExpiresOn,
                    Comparator.nullsLast(Comparator.naturalOrder())));
            BigDecimal quantity = productBatches.stream().map(FridgeItem::getQuantity)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            result.add(new StockLevel(product, ruleByProduct.get(id), productBatches, quantity,
                    onOrder.getOrDefault(id, BigDecimal.ZERO), dailyUse.getOrDefault(id, BigDecimal.ZERO)));
        });
        return result;
    }

    private Map<UUID, BigDecimal> dailyUse(UUID householdId) {
        Instant now = clock.instant();
        Map<UUID, BigDecimal> used = new HashMap<>();
        Map<UUID, Instant> first = new HashMap<>();
        for (FridgeEvent event : events.findSince(householdId, now.minus(Duration.ofDays(HISTORY_DAYS)))) {
            if (event.getType() == EventType.CONSUMED) {
                used.merge(event.getProduct().getId(), event.getQuantity(), BigDecimal::add);
                first.merge(event.getProduct().getId(), event.getOccurredAt(), (a, b) -> a.isBefore(b) ? a : b);
            }
        }
        used.keySet().removeIf(id -> Duration.between(first.get(id), now).toDays() < 3);
        used.replaceAll((id, total) -> total.divide(
                BigDecimal.valueOf(Math.max(1, Duration.between(first.get(id), now).toDays())), 4, RoundingMode.HALF_UP));
        return used;
    }
}
