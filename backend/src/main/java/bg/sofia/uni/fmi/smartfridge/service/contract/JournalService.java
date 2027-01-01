package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;

import java.util.UUID;

/**
 * Service contract for the audit log and the notifications. Every method joins the caller's transaction.
 */
public interface JournalService {
    /**
     * Writes an entry to the audit log.
     *
     * @param householdId the id of the household
     * @param actor       who performed the action
     * @param action      a short name of the action
     * @param detail      the details of the action
     * @param orderId     the related order, or {@code null}
     */
    void audit(UUID householdId, String actor, String action, String detail, UUID orderId);

    /**
     * Creates a notification.
     *
     * @param householdId the id of the household
     * @param type        the {@link NotificationType}
     * @param title       the title
     * @param body        the text
     * @param orderId     the related order, or {@code null}
     */
    void notify(UUID householdId, NotificationType type, String title, String body, UUID orderId);

    /**
     * Creates a notification unless one with the same key already exists.
     *
     * @param householdId the id of the household
     * @param type        the {@link NotificationType}
     * @param title       the title
     * @param body        the text
     * @param key         the key that identifies repeated notifications
     */
    void notifyOnce(UUID householdId, NotificationType type, String title, String body, String key);
}
