package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * Service contract for deciding whether an order may proceed without approval.
 */
public interface OrderDecisionService {
    /**
     * Runs the rule checks on an order, stores their results and sets the status to
     * {@link OrderStatus#SCHEDULED} or {@link OrderStatus#AWAITING_APPROVAL}, with an explanation.
     *
     * @param order  the order
     * @param policy the policy of the household
     */
    void decide(PurchaseOrder order, Policy policy);

    /**
     * Returns the amount spent and held today.
     *
     * @param householdId the id of the household
     * @return the amount
     */
    BigDecimal spentToday(UUID householdId);

    /**
     * Returns the amount spent and held this month.
     *
     * @param householdId the id of the household
     * @return the amount
     */
    BigDecimal spentThisMonth(UUID householdId);

    /**
     * Returns what an order costs the household: the charged total of a delivered order, otherwise the held total,
     * minus refunds.
     *
     * @param order the order
     * @return the amount
     */
    static BigDecimal netCost(PurchaseOrder order) {
        BigDecimal cost = order.getStatus() == OrderStatus.DELIVERED ? order.getChargedTotal() : order.getTotal();
        return cost.subtract(order.getRefundedTotal());
    }
}
