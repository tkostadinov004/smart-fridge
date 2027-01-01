package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.order.InvalidOrderStateException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;

import java.util.List;
import java.util.UUID;

/**
 * Service contract that drives orders from a stock change to payment.
 */
public interface OrderFlowService {
    /**
     * Creates orders for the products that reached their minimum and places those that may proceed immediately.
     *
     * @param householdId the id of the household
     * @return the ids of the created orders
     */
    List<UUID> checkStock(UUID householdId);

    /**
     * Approves and places an order. A declined payment or missing stock is recorded on the order.
     *
     * @param user    the logged-in user
     * @param orderId the id of the order
     * @throws NotHouseholdOwnerException if the user is not the owner
     * @throws InvalidOrderStateException if the order has been cancelled
     */
    void approve(AuthUser user, UUID orderId);

    /**
     * Places a scheduled order whose review time has passed.
     *
     * @param orderId the id of the order
     */
    void placeScheduled(UUID orderId);

    /**
     * Marks a paid order as sent by the merchant.
     *
     * @param orderId the id of the order
     */
    void ship(UUID orderId);
}
