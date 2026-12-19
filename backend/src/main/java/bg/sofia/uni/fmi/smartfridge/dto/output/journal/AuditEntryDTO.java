package bg.sofia.uni.fmi.smartfridge.dto.output.journal;

import bg.sofia.uni.fmi.smartfridge.model.journal.AuditEntry;

import java.time.Instant;

/**
 * An entry of the audit log.
 */
public record AuditEntryDTO(
        Long id,
        String actor,
        String action,
        String detail,
        Long orderId,
        Instant at) {

    public static AuditEntryDTO from(AuditEntry entry) {
        return new AuditEntryDTO(entry.getId(), entry.getActor(), entry.getAction(), entry.getDetail(),
                entry.getOrderId(), entry.getOccurredAt());
    }
}
