package bg.sofia.uni.fmi.smartfridge.response;

import java.util.Map;

/**
 * Response body of every error. {@code fields} maps invalid request fields to their messages and is empty otherwise.
 */
public record ErrorResponse(String message, Map<String, String> fields) {
}
