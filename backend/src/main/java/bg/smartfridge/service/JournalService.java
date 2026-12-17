package bg.smartfridge.service;

import bg.smartfridge.domain.AuditEntry;
import bg.smartfridge.domain.Notification;
import bg.smartfridge.domain.NotificationType;
import bg.smartfridge.repo.AuditEntryRepository;
import bg.smartfridge.repo.NotificationRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;

/** Известия и журнал. Записват се в транзакцията на самото действие, така че не могат да се разминат с него. */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class JournalService {

    /** Името, с което системата подписва собствените си действия. */
    public static final String SYSTEM = "Системата";

    private final NotificationRepository notifications;
    private final AuditEntryRepository audit;
    private final Clock clock;

    public JournalService(NotificationRepository notifications, AuditEntryRepository audit, Clock clock) {
        this.notifications = notifications;
        this.audit = audit;
        this.clock = clock;
    }

    public void audit(Long householdId, String actor, String action, String detail, Long orderId) {
        AuditEntry entry = new AuditEntry();
        entry.setHouseholdId(householdId);
        entry.setActor(actor);
        entry.setAction(action);
        entry.setDetail(Texts.limit(detail, 600));
        entry.setOrderId(orderId);
        entry.setOccurredAt(clock.instant());
        audit.save(entry);
    }

    public void notify(Long householdId, NotificationType type, String title, String body, Long orderId) {
        save(householdId, type, title, body, orderId, null);
    }

    /** Праща известието само веднъж за дадения ключ. */
    public void notifyOnce(Long householdId, NotificationType type, String title, String body, String key) {
        if (!notifications.existsByHouseholdIdAndDedupeKey(householdId, key)) {
            save(householdId, type, title, body, null, key);
        }
    }

    private void save(Long householdId, NotificationType type, String title, String body, Long orderId, String key) {
        Notification notification = new Notification();
        notification.setHouseholdId(householdId);
        notification.setType(type);
        notification.setTitle(Texts.limit(title, 200));
        notification.setBody(Texts.limit(body, 600));
        notification.setOrderId(orderId);
        notification.setDedupeKey(key);
        notification.setCreatedAt(clock.instant());
        notifications.save(notification);
    }
}
