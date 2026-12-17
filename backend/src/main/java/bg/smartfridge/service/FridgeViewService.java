package bg.smartfridge.service;

import bg.smartfridge.domain.StockRule;
import bg.smartfridge.repo.FridgeEventRepository;
import bg.smartfridge.web.Views;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Set;

/** Данните за екрана „Хладилник“. */
@Service
@Transactional(readOnly = true)
public class FridgeViewService {

    private final StockService stock;
    private final FridgeEventRepository events;
    private final Clock clock;

    public FridgeViewService(StockService stock, FridgeEventRepository events, Clock clock) {
        this.stock = stock;
        this.events = events;
        this.clock = clock;
    }

    public List<Views.StockView> stock(Long householdId) {
        return stock.levels(householdId).stream().map(level -> new Views.StockView(level.product().getId(),
                level.product().getName(), level.product().getCategory(), level.product().getUnit(),
                level.product().getVessel(), level.quantity(), level.fullQuantity(), level.onOrder(), level.isLow(),
                level.nearestExpiry(), level.daysLeft(), rule(level.rule()),
                level.batches().stream().map(item -> new Views.Batch(item.getId(), item.getBrand(), item.getQuantity(),
                        item.getAddedAt(), item.getExpiresOn())).toList())).toList();
    }

    /** Кой какво е сложил или свършил през последните 30 дни. */
    public List<Views.EventView> events(Long householdId) {
        return events.findSince(householdId, clock.instant().minus(Duration.ofDays(30))).stream().limit(200)
                .map(event -> new Views.EventView(event.getId(), event.getProduct().getName(), event.getProduct().getUnit(),
                        event.getType(), event.getQuantity(), event.getActor(), event.getNote(), event.getOccurredAt()))
                .toList();
    }

    private static Views.RuleView rule(StockRule rule) {
        return rule == null ? null : new Views.RuleView(rule.getMinQuantity(), rule.getRefillMode(),
                rule.getRefillAmount(), rule.getMaxUnitPrice(), Set.copyOf(rule.getBrands()), rule.getSnoozedUntil());
    }
}
