package bg.sofia.uni.fmi.smartfridge.service.provider;

import bg.sofia.uni.fmi.smartfridge.exception.payment.InvalidCardException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.PaymentDeclinedException;

import java.math.BigDecimal;

/**
 * Gateway to the card payment provider.
 *
 * <p>Every money operation takes an idempotency key, so that repeating it has no effect.</p>
 */
public interface PaymentProvider {

    /**
     * A registered card.
     *
     * @param token the token used for payments with the card
     * @param label a masked label of the card to show to the user
     */
    record Card(String token, String label) {
    }

    /**
     * Registers a card.
     *
     * @param cardId the id of the card
     * @return the registered {@link Card}
     * @throws InvalidCardException if the card is unknown
     */
    Card register(String cardId);

    /**
     * Holds an amount on a card.
     *
     * @param token  the token of the card
     * @param amount the amount to hold
     * @param key    the idempotency key
     * @return the reference of the hold
     * @throws PaymentDeclinedException if the card cannot pay the amount
     */
    String authorize(String token, BigDecimal amount, String key);

    /**
     * Charges an amount from a hold and releases the rest.
     *
     * @param reference the reference of the hold
     * @param amount    the amount to charge
     * @param key       the idempotency key
     */
    void capture(String reference, BigDecimal amount, String key);

    /**
     * Releases a hold without charging anything.
     *
     * @param reference the reference of the hold
     * @param key       the idempotency key
     */
    void release(String reference, String key);

    /**
     * Returns an amount of a charged payment.
     *
     * @param reference the reference of the payment
     * @param amount    the amount to return
     * @param key       the idempotency key
     */
    void refund(String reference, BigDecimal amount, String key);
}
