package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.order.InvalidOrderStateException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OrderExecutionException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OrderNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OutOfStockException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.PaymentDeclinedException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderLine;
import bg.sofia.uni.fmi.smartfridge.utils.Constants;

import java.util.Map;
import java.util.UUID;

/**
 * Service contract for paying for, delivering, cancelling and refunding orders.
 */
public interface OrderExecutionService {
    /**
     * Reserves the merchant stock and authorizes the payment of an order. An automatic placement first runs the rule
     * checks again and stops if they no longer pass.
     *
     * @param householdId the id of the household
     * @param orderId     the id of the order
     * @param actor       who places the order
     * @param automatic   whether the system places the order on its own
     * @throws OrderNotFoundException      if the order does not belong to the household
     * @throws InvalidOrderStateException  if the order has been cancelled
     * @throws OutOfStockException         if the merchant no longer has enough packs
     * @throws PaymentDeclinedException    if the payment is declined
     */
    void place(UUID householdId, UUID orderId, String actor, boolean automatic);

    /**
     * Confirms the delivery of an order, charges only for what was delivered and puts it in the fridge.
     *
     * @param user           the logged-in user
     * @param orderId        the id of the order
     * @param deliveredPacks delivered packs by order line id. Missing lines count as fully delivered.
     * @throws OrderNotFoundException     if the order does not belong to the household
     * @throws InvalidOrderStateException if the order has not been paid
     * @throws InvalidRequestException    if a delivered quantity is out of range
     */
    void deliver(AuthUser user, UUID orderId, Map<UUID, Integer> deliveredPacks);

    /**
     * Cancels an order that has not been sent, releases its payment and stops automatic orders of its products
     * for some days.
     *
     * @param user       the logged-in user
     * @param orderId    the id of the order
     * @param snoozeDays for how many days the products are not ordered automatically
     * @throws NotHouseholdOwnerException if the user is not the owner
     * @throws OrderNotFoundException     if the order does not belong to the household
     * @throws InvalidOrderStateException if the order has already been sent
     */
    void cancel(AuthUser user, UUID orderId, int snoozeDays);

    /**
     * Records a failed placement on the order and notifies the household. After
     * {@link Constants#MAX_PAYMENT_ATTEMPTS} declined payments the order is cancelled.
     *
     * @param householdId the id of the household
     * @param orderId     the id of the order
     * @param failure     the {@link OrderExecutionException} that stopped the placement
     */
    void recordFailure(UUID householdId, UUID orderId, OrderExecutionException failure);

    /**
     * Refunds returned packs of a delivered order. Repeating a request with the same id has no effect.
     *
     * @param user      the logged-in user
     * @param orderId   the id of the order
     * @param packs     returned packs by order line id
     * @param reason    the reason of the return
     * @param requestId the id of the request, for idempotency
     * @throws NotHouseholdOwnerException if the user is not the owner
     * @throws InvalidOrderStateException if the order has not been delivered
     * @throws InvalidRequestException    if nothing or too much is returned
     */
    void refund(AuthUser user, UUID orderId, Map<UUID, Integer> packs, String reason, String requestId);

    /**
     * Marks a paid order as sent by the merchant.
     *
     * @param householdId the id of the household
     * @param orderId     the id of the order
     */
    void ship(UUID householdId, UUID orderId);

    /**
     * Stops automatic orders of the product of an order line for some days.
     *
     * @param householdId the id of the household
     * @param line        the order line
     * @param days        for how many days
     */
    void snooze(UUID householdId, OrderLine line, int days);
}
