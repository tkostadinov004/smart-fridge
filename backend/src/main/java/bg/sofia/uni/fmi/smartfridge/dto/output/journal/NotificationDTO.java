package bg.sofia.uni.fmi.smartfridge.dto.output.journal;

import bg.sofia.uni.fmi.smartfridge.model.journal.Notification;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;

import java.time.Instant;

/**
 * An in-app notification.
 */
public record NotificationDTO(
        Long id,
        NotificationType type,
        String title,
        String body,
        Long orderId,
        Instant createdAt,
        boolean read) {

    public static NotificationDTO from(Notification notification) {
        return new NotificationDTO(notification.getId(), notification.getType(), notification.getTitle(),
                notification.getBody(), notification.getOrderId(), notification.getCreatedAt(),
                notification.getReadAt() != null);
    }
}
