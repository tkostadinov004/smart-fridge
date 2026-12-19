package bg.sofia.uni.fmi.smartfridge.utils;

import bg.sofia.uni.fmi.smartfridge.response.ErrorResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Map;

public final class CommonUtils {
    private CommonUtils() {
    }

    public static ResponseEntity<ErrorResponse> buildErrorResponse(HttpStatus status, String message) {
        return buildErrorResponse(status, message, Map.of());
    }

    public static ResponseEntity<ErrorResponse> buildErrorResponse(HttpStatus status, String message,
                                                                   Map<String, String> fields) {
        return ResponseEntity.status(status).body(new ErrorResponse(message, fields));
    }
}
