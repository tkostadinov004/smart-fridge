package bg.sofia.uni.fmi.smartfridge.dto.input.policy;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;

/**
 * Request body for vacation mode. A {@code null} date turns it off.
 */
@Schema(description = "Request body for vacation mode.")
public record VacationDTO(
        @Schema(description = "Last day without automatic orders. Must not be in the past. A missing date turns vacation mode off. Format: YYYY-MM-DD.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date")
        LocalDate until) {
}
