package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.model.journal.AuditEntry;
import bg.sofia.uni.fmi.smartfridge.model.journal.Notification;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;
import bg.sofia.uni.fmi.smartfridge.repository.AuditEntryRepository;
import bg.sofia.uni.fmi.smartfridge.repository.NotificationRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class JournalServiceImplTests {
    @Mock
    private NotificationRepository notifications;
    @Mock
    private AuditEntryRepository audit;

    private JournalServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new JournalServiceImpl(notifications, audit, CLOCK);
    }

    @Test
    void testAudit_SavesEntry() {
        service.audit(HOUSEHOLD_ID, "Owner", "Refund", "Detail", ORDER_ID);

        ArgumentCaptor<AuditEntry> captor = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit, times(1)).save(captor.capture());
        assertEquals(HOUSEHOLD_ID, captor.getValue().getHouseholdId());
        assertEquals("Owner", captor.getValue().getActor());
        assertEquals("Refund", captor.getValue().getAction());
        assertEquals("Detail", captor.getValue().getDetail());
        assertEquals(ORDER_ID, captor.getValue().getOrderId());
        assertEquals(NOW, captor.getValue().getOccurredAt());
    }

    @Test
    void testAudit_ShortensLongDetail() {
        service.audit(HOUSEHOLD_ID, "Owner", "Refund", "x".repeat(700), null);

        ArgumentCaptor<AuditEntry> captor = ArgumentCaptor.forClass(AuditEntry.class);
        verify(audit, times(1)).save(captor.capture());
        assertEquals(600, captor.getValue().getDetail().length());
        assertTrue(captor.getValue().getDetail().endsWith("…"));
    }

    @Test
    void testNotify_SavesNotificationWithoutKey() {
        service.notify(HOUSEHOLD_ID, NotificationType.PAYMENT, "Title", "Body", ORDER_ID);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notifications, times(1)).save(captor.capture());
        assertEquals(HOUSEHOLD_ID, captor.getValue().getHouseholdId());
        assertEquals(NotificationType.PAYMENT, captor.getValue().getType());
        assertEquals("Title", captor.getValue().getTitle());
        assertEquals("Body", captor.getValue().getBody());
        assertEquals(ORDER_ID, captor.getValue().getOrderId());
        assertNull(captor.getValue().getDedupeKey());
        assertEquals(NOW, captor.getValue().getCreatedAt());
    }

    @Test
    void testNotify_ShortensLongTitle() {
        service.notify(HOUSEHOLD_ID, NotificationType.PAYMENT, "t".repeat(250), "Body", null);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notifications, times(1)).save(captor.capture());
        assertEquals(200, captor.getValue().getTitle().length());
    }

    @Test
    void testNotifyOnce_SkipsRepeatedNotification() {
        when(notifications.existsByHouseholdIdAndDedupeKey(HOUSEHOLD_ID, "key")).thenReturn(true);

        service.notifyOnce(HOUSEHOLD_ID, NotificationType.EXPIRY, "Title", "Body", "key");

        verify(notifications, never()).save(any());
    }

    @Test
    void testNotifyOnce_SavesFirstNotification() {
        when(notifications.existsByHouseholdIdAndDedupeKey(HOUSEHOLD_ID, "key")).thenReturn(false);

        service.notifyOnce(HOUSEHOLD_ID, NotificationType.EXPIRY, "Title", "Body", "key");

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notifications, times(1)).save(captor.capture());
        assertEquals("key", captor.getValue().getDedupeKey());
        assertNull(captor.getValue().getOrderId());
    }
}
