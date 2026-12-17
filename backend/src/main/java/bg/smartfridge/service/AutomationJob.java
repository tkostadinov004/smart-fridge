package bg.smartfridge.service;

import bg.smartfridge.domain.OrderStatus;
import bg.smartfridge.repo.HouseholdRepository;
import bg.smartfridge.repo.PurchaseOrderRepository;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/** Действията, които стават без човек: изтекли прозорци за преглед, симулирано изпращане, напомняния. */
@Component
@ConditionalOnProperty(name = "app.scheduler.enabled", havingValue = "true")
public class AutomationJob {

    private static final Logger log = LoggerFactory.getLogger(AutomationJob.class);

    private final OrderFlow flow;
    private final ReminderService reminders;
    private final PurchaseOrderRepository orders;
    private final HouseholdRepository households;
    private final Clock clock;
    private final Duration shipAfter;

    public AutomationJob(OrderFlow flow, ReminderService reminders, PurchaseOrderRepository orders,
                         HouseholdRepository households, Clock clock,
                         @Value("${app.simulation.ship-after-seconds}") long shipAfterSeconds) {
        this.flow = flow;
        this.reminders = reminders;
        this.orders = orders;
        this.households = households;
        this.clock = clock;
        this.shipAfter = Duration.ofSeconds(shipAfterSeconds);
    }

    @Scheduled(fixedDelayString = "${app.scheduler.tick-ms}")
    public void advanceOrders() {
        forEach(orders.findDueIds(OrderStatus.SCHEDULED, clock.instant()), flow::placeScheduled);
        forEach(orders.findPlacedBefore(OrderStatus.PAID, clock.instant().minus(shipAfter)), flow::ship);
    }

    @Scheduled(fixedDelayString = "${app.scheduler.housekeeping-ms}")
    public void housekeeping() {
        forEach(households.findAllIds(), id -> {
            reminders.remind(id);
            flow.checkStock(id);
        });
    }

    /** Проблем с един запис не бива да спира останалите. */
    private static void forEach(List<Long> ids, Consumer<Long> action) {
        for (Long id : ids) {
            try {
                action.accept(id);
            } catch (RuntimeException e) {
                log.warn("Автоматичната стъпка за запис {} не успя", id, e);
            }
        }
    }
}
