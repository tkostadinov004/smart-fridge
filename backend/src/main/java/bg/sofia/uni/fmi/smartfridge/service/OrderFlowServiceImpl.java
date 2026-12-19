package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.exception.order.OrderExecutionException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OrderNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.repository.PurchaseOrderRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderExecutionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReplenishmentService;
import bg.sofia.uni.fmi.smartfridge.utils.Constants;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.List;

@Service
public class OrderFlowServiceImpl implements OrderFlowService {

    private final ReplenishmentService replenishment;
    private final OrderExecutionService executor;
    private final PurchaseOrderRepository orders;
    private final Clock clock;

    public OrderFlowServiceImpl(ReplenishmentService replenishment, OrderExecutionService executor, PurchaseOrderRepository orders, Clock clock) {
        this.replenishment = replenishment;
        this.executor = executor;
        this.orders = orders;
        this.clock = clock;
    }

    @Override
    public List<Long> checkStock(Long householdId) {
        List<Long> created = replenishment.evaluate(householdId);
        if (!created.isEmpty()) {
            List<Long> due = orders.findDueIds(OrderStatus.SCHEDULED, clock.instant());
            created.stream().filter(due::contains).forEach(id -> place(householdId, id, Constants.SYSTEM_ACTOR, true));
        }
        return created;
    }

    @Override
    public void approve(AuthUser user, Long orderId) {
        user.requireOwner();
        place(user.householdId(), orderId, user.name(), false);
    }

    @Override
    public void placeScheduled(Long orderId) {
        place(householdOf(orderId), orderId, Constants.SYSTEM_ACTOR, true);
    }

    @Override
    public void ship(Long orderId) {
        executor.ship(householdOf(orderId), orderId);
    }

    private void place(Long householdId, Long orderId, String actor, boolean automatic) {
        try {
            executor.place(householdId, orderId, actor, automatic);
        } catch (OrderExecutionException failure) {
            executor.recordFailure(householdId, orderId, failure);
        }
    }

    private Long householdOf(Long orderId) {
        return orders.findById(orderId).orElseThrow(() -> new OrderNotFoundException(ExceptionMessages.Order.orderNotFound())).getHouseholdId();
    }
}
