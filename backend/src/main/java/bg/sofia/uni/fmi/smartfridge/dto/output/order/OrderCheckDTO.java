package bg.sofia.uni.fmi.smartfridge.dto.output.order;

import bg.sofia.uni.fmi.smartfridge.model.order.CheckCode;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderCheck;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Result of one rule check of an order.
 */
@Schema(description = "Response body containing the result of one rule check of an order.")
public record OrderCheckDTO(
        @Schema(description = "Rule that was checked.", requiredMode = Schema.RequiredMode.REQUIRED)
        CheckCode code,
        @Schema(description = "Indicates whether the order satisfies the rule.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        boolean passed,
        @Schema(description = "Explanation of the result.", requiredMode = Schema.RequiredMode.REQUIRED)
        String message) {

    public static OrderCheckDTO from(OrderCheck check) {
        return new OrderCheckDTO(check.getCode(), check.isPassed(), check.getMessage());
    }
}
