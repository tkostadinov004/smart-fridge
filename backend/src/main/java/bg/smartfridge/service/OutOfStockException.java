package bg.smartfridge.service;

import org.springframework.http.HttpStatus;

/** Търговецът вече няма достатъчно от продукта. */
public class OutOfStockException extends BusinessException {

    public OutOfStockException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
