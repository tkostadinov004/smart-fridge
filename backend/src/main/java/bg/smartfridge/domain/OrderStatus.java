package bg.smartfridge.domain;

import java.util.EnumSet;
import java.util.Set;

/**
 * Жизнен цикъл на поръчка.
 * <pre>
 * AWAITING_APPROVAL ──одобрение──┐
 *                                ├─► PAID ─► SHIPPED ─► DELIVERED
 * SCHEDULED ──изтекъл преглед────┘
 *      (при отказано плащане: PAYMENT_FAILED; при отказ: CANCELLED)
 * </pre>
 */
public enum OrderStatus {
    AWAITING_APPROVAL, SCHEDULED, PAYMENT_FAILED, PAID, SHIPPED, DELIVERED, CANCELLED;

    /** Още не е платена и може да се променя. */
    public static final Set<OrderStatus> PENDING = EnumSet.of(AWAITING_APPROVAL, SCHEDULED, PAYMENT_FAILED);
    /** Платена е (сумата е блокирана), но не е приета. */
    public static final Set<OrderStatus> IN_TRANSIT = EnumSet.of(PAID, SHIPPED);
    /** Продуктите в тези поръчки вече са „на път“ и не се поръчват повторно. */
    public static final Set<OrderStatus> OPEN = EnumSet.of(AWAITING_APPROVAL, SCHEDULED, PAYMENT_FAILED, PAID, SHIPPED);

    public boolean isPending() {
        return PENDING.contains(this);
    }

    public boolean isInTransit() {
        return IN_TRANSIT.contains(this);
    }
}
