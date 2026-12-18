package bg.smartfridge.service;

import org.springframework.http.HttpStatus;

public class OutOfStockException extends BusinessException {

    public OutOfStockException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
