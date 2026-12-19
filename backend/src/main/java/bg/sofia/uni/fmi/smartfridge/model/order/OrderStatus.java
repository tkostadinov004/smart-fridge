package bg.sofia.uni.fmi.smartfridge.model.order;

import java.util.EnumSet;
import java.util.Set;

public enum OrderStatus {
    AWAITING_APPROVAL, SCHEDULED, PAYMENT_FAILED, PAID, SHIPPED, DELIVERED, CANCELLED;

    public static final Set<OrderStatus> PENDING = EnumSet.of(AWAITING_APPROVAL, SCHEDULED, PAYMENT_FAILED);
    public static final Set<OrderStatus> IN_TRANSIT = EnumSet.of(PAID, SHIPPED);
    public static final Set<OrderStatus> OPEN = EnumSet.of(AWAITING_APPROVAL, SCHEDULED, PAYMENT_FAILED, PAID, SHIPPED);

    public boolean isPending() {
        return PENDING.contains(this);
    }

    public boolean isInTransit() {
        return IN_TRANSIT.contains(this);
    }
}
