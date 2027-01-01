package bg.sofia.uni.fmi.smartfridge.service.contract;

import java.util.UUID;

/**
 * Service contract for expiry and plan reminders.
 */
public interface ReminderService {
    /**
     * Notifies the household once about products that expire soon or have expired and about plans for today.
     *
     * @param householdId the id of the household
     */
    void remind(UUID householdId);
}
