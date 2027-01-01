package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.model.journal.AuditEntry;
import bg.sofia.uni.fmi.smartfridge.model.journal.Notification;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;
import bg.sofia.uni.fmi.smartfridge.repository.AuditEntryRepository;
import bg.sofia.uni.fmi.smartfridge.repository.NotificationRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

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
    public void audit(UUID householdId, String actor, String action, String detail, UUID orderId) {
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
    public void notify(UUID householdId, NotificationType type, String title, String body, UUID orderId) {
        save(householdId, type, title, body, orderId, null);
    }

    @Override
    public void notifyOnce(UUID householdId, NotificationType type, String title, String body, String key) {
        if (!notifications.existsByHouseholdIdAndDedupeKey(householdId, key)) {
            save(householdId, type, title, body, null, key);
        }
    }

    private void save(UUID householdId, NotificationType type, String title, String body, UUID orderId, String key) {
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
