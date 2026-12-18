package bg.smartfridge.service;

import org.springframework.http.HttpStatus;

public class PaymentDeclinedException extends BusinessException {

    public PaymentDeclinedException(String message) {
        super(HttpStatus.PAYMENT_REQUIRED, message);
    }
}
