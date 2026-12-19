package bg.smartfridge.dto.output.order;

import bg.smartfridge.model.order.CheckCode;
import bg.smartfridge.model.order.OrderCheck;

/**
 * Result of one rule check of an order.
 */
public record OrderCheckDTO(
        CheckCode code,
        boolean passed,
        String message) {

    public static OrderCheckDTO from(OrderCheck check) {
        return new OrderCheckDTO(check.getCode(), check.isPassed(), check.getMessage());
    }
}
