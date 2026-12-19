package bg.sofia.uni.fmi.smartfridge.service.provider;

import java.math.BigDecimal;

public interface PaymentProvider {

    record Card(String token, String label) {
    }

    Card register(String cardId);

    String authorize(String token, BigDecimal amount, String key);

    void capture(String reference, BigDecimal amount, String key);

    void release(String reference, String key);

    void refund(String reference, BigDecimal amount, String key);
}
