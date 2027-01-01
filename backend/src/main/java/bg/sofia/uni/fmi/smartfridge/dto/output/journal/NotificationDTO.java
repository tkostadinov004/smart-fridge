package bg.sofia.uni.fmi.smartfridge.dto.output.journal;

import bg.sofia.uni.fmi.smartfridge.model.journal.Notification;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;

import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.UUID;

/**
 * An in-app notification.
 */
@Schema(description = "Response body containing an in-app notification.")
public record NotificationDTO(
        @Schema(description = "UUID of the notification.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "What the notification is about.", requiredMode = Schema.RequiredMode.REQUIRED)
        NotificationType type,
        @Schema(description = "Title of the notification.", requiredMode = Schema.RequiredMode.REQUIRED)
        String title,
        @Schema(description = "Text of the notification.", requiredMode = Schema.RequiredMode.REQUIRED)
        String body,
        @Schema(description = "UUID of the order the notification is about.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        UUID orderId,
        @Schema(description = "Timestamp when the notification was created. Format: ISO 8601 in UTC (YYYY-MM-DDTHH:mm:ssZ).",
                requiredMode = Schema.RequiredMode.REQUIRED, type = "string", format = "date-time")
        Instant createdAt,
        @Schema(description = "Indicates whether the notification is marked as read.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        boolean read) {

    public static NotificationDTO from(Notification notification) {
        return new NotificationDTO(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getBody(), notification.getOrderId(), notification.getCreatedAt(),
                notification.getReadAt() != null);
    }
}
