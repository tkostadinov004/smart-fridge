package bg.smartfridge.service;

import bg.smartfridge.model.journal.AuditEntry;
import bg.smartfridge.model.journal.Notification;
import bg.smartfridge.model.journal.NotificationType;
import bg.smartfridge.repository.AuditEntryRepository;
import bg.smartfridge.repository.NotificationRepository;
import bg.smartfridge.service.contract.JournalService;
import bg.smartfridge.utils.TextUtils;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class JournalServiceImpl implements JournalService {

    private final NotificationRepository notifications;
    private final AuditEntryRepository audit;
    private final Clock clock;

    public JournalServiceImpl(NotificationRepository notifications, AuditEntryRepository audit, Clock clock) {
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock;
    }

    @Override
    public void audit(Long householdId, String actor, String action, String detail, Long orderId) {
        AuditEntry entry = new AuditEntry();
        entry.setHouseholdId(householdId);
        entry.setActor(actor);
        entry.setAction(action);
        entry.setDetail(TextUtils.limit(detail, 600));
        entry.setOrderId(orderId);
        entry.setOccurredAt(clock.instant());
        audit.save(entry);
    }

    @Override
    public void notify(Long householdId, NotificationType type, String title, String body, Long orderId) {
        save(householdId, type, title, body, orderId, null);
    }

    @Override
    public void notifyOnce(Long householdId, NotificationType type, String title, String body, String key) {
        if (!notifications.existsByHouseholdIdAndDedupeKey(householdId, key)) {
            save(householdId, type, title, body, null, key);
        }
    }

    private void save(Long householdId, NotificationType type, String title, String body, Long orderId, String key) {
        Notification notification = new Notification();
        notification.setHouseholdId(householdId);
        notification.setType(type);
        notification.setTitle(TextUtils.limit(title, 200));
        notification.setBody(TextUtils.limit(body, 600));
        notification.setOrderId(orderId);
        notification.setDedupeKey(key);
        notification.setCreatedAt(clock.instant());
        notifications.save(notification);
    }
}
