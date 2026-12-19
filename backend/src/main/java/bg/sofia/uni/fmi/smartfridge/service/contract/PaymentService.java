package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.PaymentDeclinedException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;

import java.math.BigDecimal;

/**
 * Service contract for the wallet and the payments of orders.
 */
public interface PaymentService {
    /**
     * Adds money to the wallet. Repeating a request with the same id has no effect.
     *
     * @param user      the logged-in user
     * @param amount    the amount
     * @param requestId the id of the request, for idempotency
     * @throws NotHouseholdOwnerException if the user is not the owner
     */
    void topUp(AuthUser user, BigDecimal amount, String requestId);

    /**
     * Holds the total of an order with the payment method of the policy.
     *
     * @param order  the order
     * @param policy the policy of the household
     * @throws PaymentDeclinedException if the wallet or the card cannot pay
     */
    void authorize(PurchaseOrder order, Policy policy);

    /**
     * Charges the delivered amount of an order and releases the rest of the hold.
     *
     * @param order   the order
     * @param charged the amount to charge
     */
    void capture(PurchaseOrder order, BigDecimal charged);

    /**
     * Releases the hold of a cancelled order.
     *
     * @param order the order
     */
    void release(PurchaseOrder order);

    /**
     * Checks whether a refund request has already been processed.
     *
     * @param order     the order
     * @param requestId the id of the refund request
     * @return {@code true} if the refund exists
     */
    boolean isRefunded(PurchaseOrder order, String requestId);

    /**
     * Returns money for an order.
     *
     * @param order     the order
     * @param amount    the amount
     * @param requestId the id of the refund request
     */
    void refund(PurchaseOrder order, BigDecimal amount, String requestId);

    /**
     * Records a declined payment attempt.
     *
     * @param order   the order
     * @param method  the payment method that was tried
     * @param message the reason of the decline
     */
    void recordDecline(PurchaseOrder order, PaymentType method, String message);
}
