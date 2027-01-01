package bg.sofia.uni.fmi.smartfridge.dto.output.journal;

import bg.sofia.uni.fmi.smartfridge.model.journal.AuditEntry;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * An entry of the audit log.
 */
@Schema(description = "Response body containing an entry of the audit log.")
public record AuditEntryDTO(
        @Schema(description = "UUID of the entry.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "Name of the user or merchant who acted, or of the system.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String actor,
        @Schema(description = "Short name of the action.", requiredMode = Schema.RequiredMode.REQUIRED)
        String action,
        @Schema(description = "Details of the action.", requiredMode = Schema.RequiredMode.REQUIRED)
        String detail,
        @Schema(description = "UUID of the order the entry is about.", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        UUID orderId,
        @Schema(description = "Timestamp of the action. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.REQUIRED, type = "string", format = "date-time")
        Instant at) {

    public static AuditEntryDTO from(AuditEntry entry) {
        return new AuditEntryDTO(entry.getId(), entry.getActor(), entry.getAction(), entry.getDetail(),
                entry.getOrderId(), entry.getOccurredAt());
    }
}
