package bg.sofia.uni.fmi.smartfridge.dto.output.order;

import bg.sofia.uni.fmi.smartfridge.model.order.OrderOrigin;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Short form of an order, for lists.
 */
public record OrderSummaryDTO(
        Long id,
        OrderStatus status,
        OrderOrigin origin,
        String merchant,
        String triggerNote,
        BigDecimal total,
        BigDecimal chargedTotal,
        BigDecimal refundedTotal,
        PaymentType paymentType,
        Instant createdAt,
        Instant reviewUntil,
        Instant deliveredAt) {

    public static OrderSummaryDTO from(PurchaseOrder order) {
        return new OrderSummaryDTO(order.getId(), order.getStatus(), order.getOrigin(), order.getMerchant().getName(),
                order.getTriggerNote(), order.getTotal(), order.getChargedTotal(), order.getRefundedTotal(),
                order.getPaymentType(), order.getCreatedAt(), order.getReviewUntil(), order.getDeliveredAt());
    }
}
