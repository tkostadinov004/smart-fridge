package bg.smartfridge.service;

import bg.smartfridge.domain.OrderStatus;
import bg.smartfridge.repo.PurchaseOrderRepository;
import bg.smartfridge.security.AuthUser;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.List;

/**
 * Свързва отделните транзакции. Нарочно няма собствена: неуспешното плащане първо се отменя изцяло,
 * а чак след това се записва като неуспешен опит.
 */
@Service
public class OrderFlow {

    private final ReplenishmentService replenishment;
    private final OrderExecutor executor;
    private final PurchaseOrderRepository orders;
    private final Clock clock;

    public OrderFlow(ReplenishmentService replenishment, OrderExecutor executor, PurchaseOrderRepository orders, Clock clock) {
        this.replenishment = replenishment;
        this.executor = executor;
        this.orders = orders;
        this.clock = clock;
    }

    /** Проверява минимумите и веднага изпълнява поръчките, за които няма прозорец за преглед. */
    public List<Long> checkStock(Long householdId) {
        List<Long> created = replenishment.evaluate(householdId);
        if (!created.isEmpty()) {
            List<Long> due = orders.findDueIds(OrderStatus.SCHEDULED, clock.instant());
            created.stream().filter(due::contains).forEach(id -> place(householdId, id, JournalService.SYSTEM, true));
        }
        return created;
    }

    public void approve(AuthUser user, Long orderId) {
        user.requireOwner();
        place(user.householdId(), orderId, user.name(), false);
    }

    /** Поръчка с изтекъл прозорец за преглед. */
    public void placeScheduled(Long orderId) {
        place(householdOf(orderId), orderId, JournalService.SYSTEM, true);
    }

    public void ship(Long orderId) {
        executor.ship(householdOf(orderId), orderId);
    }

    private void place(Long householdId, Long orderId, String actor, boolean automatic) {
        try {
            executor.place(householdId, orderId, actor, automatic);
        } catch (PaymentDeclinedException | OutOfStockException failure) {
            executor.recordFailure(householdId, orderId, failure);
        }
    }

    private Long householdOf(Long orderId) {
        return orders.findById(orderId).orElseThrow(() -> BusinessException.notFound("Поръчката")).getHouseholdId();
    }
}
