package bg.sofia.uni.fmi.smartfridge.utils;

import bg.sofia.uni.fmi.smartfridge.response.ErrorResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

public final class CommonUtils {
    private CommonUtils() {
    }

    /**
     * Builds an error response without field errors.
     *
     * @param status  the HTTP status
     * @param message the error message
     * @return a {@link ResponseEntity} with an {@link ErrorResponse} body
     */
    public static ResponseEntity<ErrorResponse> buildErrorResponse(HttpStatus status, String message) {
        return buildErrorResponse(status, message, Map.of());
    }

    /**
     * Builds an error response.
     *
     * @param status  the HTTP status
     * @param message the error message
     * @param fields  the error messages by field name
     * @return a {@link ResponseEntity} with an {@link ErrorResponse} body
     */
    public static ResponseEntity<ErrorResponse> buildErrorResponse(HttpStatus status, String message,
                                                                   Map<String, String> fields) {
        return ResponseEntity.status(status).body(new ErrorResponse(message, fields));
    }
}
