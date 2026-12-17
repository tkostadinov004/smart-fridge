package bg.smartfridge.service;

import org.springframework.http.HttpStatus;

/** Плащането е отказано: няма средства в портфейла или доставчикът е отхвърлил картата. */
public class PaymentDeclinedException extends BusinessException {

    public PaymentDeclinedException(String message) {
        super(HttpStatus.PAYMENT_REQUIRED, message);
    }
}
