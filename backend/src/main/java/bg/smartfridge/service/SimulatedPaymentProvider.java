package bg.smartfridge.service;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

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
            throw BusinessException.invalid("Choose one of the test cards.");
        }
        return new Card("tok_" + cardId + "_" + UUID.randomUUID(), label);
    }

    @Override
    public String authorize(String token, BigDecimal amount, String key) {
        if (token.startsWith("tok_declined_")) {
            throw new PaymentDeclinedException("The bank declined the card payment.");
        }
        if (token.startsWith("tok_limited_") && amount.compareTo(SMALL_CARD_LIMIT) > 0) {
            throw new PaymentDeclinedException("The card has insufficient funds for " + Texts.money(amount) + ".");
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
