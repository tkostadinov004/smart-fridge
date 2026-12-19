package bg.sofia.uni.fmi.smartfridge.dto.input.policy;

import java.time.LocalDate;

/**
 * Request body for vacation mode. A {@code null} date turns it off.
 */
public record VacationDTO(
        LocalDate until) {
}
