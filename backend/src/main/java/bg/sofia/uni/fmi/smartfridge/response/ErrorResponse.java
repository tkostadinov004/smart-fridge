package bg.sofia.uni.fmi.smartfridge.response;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;

/**
 * Response body of every error. {@code fields} maps invalid request fields to their messages and is empty otherwise.
 */
@Schema(description = "Response body of an error.")
public record ErrorResponse(
        @Schema(description = "Description of the error.", requiredMode = Schema.RequiredMode.REQUIRED)
        String message,
        @Schema(description = "Messages of the invalid request fields by field name. Empty when the error is not about specific fields.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        Map<String, String> fields) {
}
