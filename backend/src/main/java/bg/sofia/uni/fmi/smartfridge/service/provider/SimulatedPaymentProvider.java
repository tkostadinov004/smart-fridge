package bg.sofia.uni.fmi.smartfridge.service.provider;

import bg.sofia.uni.fmi.smartfridge.exception.payment.InvalidCardException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.PaymentDeclinedException;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/**
 * {@link PaymentProvider} that simulates a bank with three test cards.
 *
 * <p>The card {@code ok} accepts every payment, {@code limited} declines payments over 20 € and
 * {@code declined} declines every payment. Capturing, releasing and refunding always succeed.</p>
 */
@Component
public class SimulatedPaymentProvider implements PaymentProvider {

    private static final BigDecimal SMALL_CARD_LIMIT = BigDecimal.valueOf(20);

    private static final Map<String, String> CARDS = Map.of(
            "ok", "Test card •••• 4242",
            "limited", "Test card up to 20 € •••• 0020",
            "declined", "Declining test card •••• 0002");

    @Override
    public Card register(String cardId) {
        String label = cardId == null ? null : CARDS.get(cardId);
        if (label == null) {
            throw new InvalidCardException(ExceptionMessages.Payment.unknownCard());
        }
        return new Card("tok_" + cardId + "_" + UUID.randomUUID(), label);
    }

    @Override
    public String authorize(String token, BigDecimal amount, String key) {
        if (token.startsWith("tok_declined_")) {
            throw new PaymentDeclinedException(ExceptionMessages.Payment.cardDeclined());
        }
        if (token.startsWith("tok_limited_") && amount.compareTo(SMALL_CARD_LIMIT) > 0) {
            throw new PaymentDeclinedException(ExceptionMessages.Payment.insufficientCard(TextUtils.money(amount)));
        }
        return "sim_" + key;
    }

    @Override
    public void capture(String reference, BigDecimal amount, String key) {
    }

    @Override
    public void release(String reference, String key) {
    }

    @Override
    public void refund(String reference, BigDecimal amount, String key) {
    }
}
