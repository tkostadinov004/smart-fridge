package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.dto.output.journal.AuditEntryDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.journal.NotificationDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.MoneyOverviewDTO;
import bg.sofia.uni.fmi.smartfridge.exception.journal.NotificationNotFoundException;

import java.util.List;
import java.util.UUID;

/**
 * Service contract for spending, notifications and the audit log.
 */
public interface ReportService {
    /**
     * Returns the wallet, the budgets, the spending by category and by month, and the last 100 payments.
     *
     * @param householdId the id of the household
     * @return {@link MoneyOverviewDTO}
     */
    MoneyOverviewDTO money(UUID householdId);

    /**
     * Returns the last 60 notifications that were not removed.
     *
     * @param householdId the id of the household
     * @return a list of {@link NotificationDTO}
     */
    List<NotificationDTO> notifications(UUID householdId);

    /**
     * Marks all notifications as read.
     *
     * @param householdId the id of the household
     */
    void markAllRead(UUID householdId);

    /**
     * Marks one notification as read.
     *
     * @param householdId    the id of the household
     * @param notificationId the id of the notification
     * @throws NotificationNotFoundException if the notification does not belong to the household
     */
    void markRead(UUID householdId, UUID notificationId);

    /**
     * Removes a notification for the whole household. A removed reminder is not created again.
     *
     * @param householdId    the id of the household
     * @param notificationId the id of the notification
     * @throws NotificationNotFoundException if the notification does not belong to the household
     */
    void dismiss(UUID householdId, UUID notificationId);

    /**
     * Returns the last 200 audit log entries.
     *
     * @param householdId the id of the household
     * @return a list of {@link AuditEntryDTO}
     */
    List<AuditEntryDTO> audit(UUID householdId);
}
