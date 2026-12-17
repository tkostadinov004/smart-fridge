package bg.smartfridge.service;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/** Доставчик в тестов режим. Не мести истински пари. Поведението зависи от избраната тестова карта. */
@Component
public class SimulatedPaymentProvider implements PaymentProvider {

    private static final BigDecimal SMALL_CARD_LIMIT = BigDecimal.valueOf(20);

    private static final Map<String, String> CARDS = Map.of(
            "ok", "Тестова карта •••• 4242",
            "limited", "Тестова карта до 20 € •••• 0020",
            "declined", "Отказваща тестова карта •••• 0002");

    @Override
    public Card register(String cardId) {
        String label = cardId == null ? null : CARDS.get(cardId);
        if (label == null) {
            throw BusinessException.invalid("Изберете една от тестовите карти.");
        }
        return new Card("tok_" + cardId + "_" + UUID.randomUUID(), label);
    }

    @Override
    public String authorize(String token, BigDecimal amount, String key) {
        if (token.startsWith("tok_declined_")) {
            throw new PaymentDeclinedException("Банката отказа плащането с картата.");
        }
        if (token.startsWith("tok_limited_") && amount.compareTo(SMALL_CARD_LIMIT) > 0) {
            throw new PaymentDeclinedException("По картата няма достатъчно средства за " + Texts.money(amount) + ".");
        }
        return "sim_" + key;
    }

    @Override
    public void capture(String reference, BigDecimal amount, String key) {
        // Тестовият доставчик приема всяко таксуване до блокираната сума.
    }

    @Override
    public void release(String reference, String key) {
        // Няма какво да се освобождава в тестов режим.
    }

    @Override
    public void refund(String reference, BigDecimal amount, String key) {
        // Няма какво да се връща в тестов режим.
    }
}
