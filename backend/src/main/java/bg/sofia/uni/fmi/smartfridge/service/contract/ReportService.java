package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.dto.output.journal.AuditEntryDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.journal.NotificationDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.MoneyOverviewDTO;

import java.util.List;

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
    MoneyOverviewDTO money(Long householdId);

    /**
     * Returns the last 60 notifications.
     *
     * @param householdId the id of the household
     * @return a list of {@link NotificationDTO}
     */
    List<NotificationDTO> notifications(Long householdId);

    /**
     * Marks all notifications as read.
     *
     * @param householdId the id of the household
     */
    void markAllRead(Long householdId);

    /**
     * Returns the last 200 audit log entries.
     *
     * @param householdId the id of the household
     * @return a list of {@link AuditEntryDTO}
     */
    List<AuditEntryDTO> audit(Long householdId);
}
