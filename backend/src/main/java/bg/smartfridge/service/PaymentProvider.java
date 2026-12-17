package bg.smartfridge.service;

import java.math.BigDecimal;

/**
 * Границата към външния платежен доставчик. Приложението подава и пази само токен; номер на карта и CVV не
 * минават през него. Ключът при всяка операция е за идемпотентност: повторена заявка със същия ключ не таксува пак.
 */
public interface PaymentProvider {

    record Card(String token, String label) {
    }

    /** Регистрира карта. При истински доставчик това става в негова форма, със SCA. */
    Card register(String cardId);

    /** Блокира сума. @return номер на операцията при доставчика */
    String authorize(String token, BigDecimal amount, String key);

    /** Таксува окончателно до блокираната сума; остатъкът се освобождава. */
    void capture(String reference, BigDecimal amount, String key);

    /** Освобождава цялата блокирана сума. */
    void release(String reference, String key);

    void refund(String reference, BigDecimal amount, String key);
}
