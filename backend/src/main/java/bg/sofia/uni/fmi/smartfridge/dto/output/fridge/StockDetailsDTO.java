package bg.sofia.uni.fmi.smartfridge.dto.output.fridge;

import bg.sofia.uni.fmi.smartfridge.model.product.Category;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * How much of a product is in the fridge and how it is replenished.
 */
@Schema(description = "Response body containing how much of a product is in the fridge and how it is replenished.")
public record StockDetailsDTO(
        @Schema(description = "UUID of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID productId,
        @Schema(description = "Name of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,
        @Schema(description = "Category of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        Category category,
        @Schema(description = "Unit of the product (l, kg or pcs).", requiredMode = Schema.RequiredMode.REQUIRED)
        String unit,
        @Schema(description = "Container the product is drawn in (e.g., BOX).",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String vessel,
        @Schema(description = "Total quantity in the fridge.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal quantity,
        @Schema(description = "Quantity at which the product counts as full.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal fullQuantity,
        @Schema(description = "Quantity in open orders.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal onOrder,
        @Schema(description = "Indicates whether the quantity is at or below the minimum of the refill rule.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        boolean low,
        @Schema(description = "Earliest expiry date of the batches. Format: YYYY-MM-DD.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, type = "string", format = "date")
        LocalDate nearestExpiry,
        @Schema(description = "For how many whole days the quantity lasts at the average daily use. Null when the product is not used.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        Integer daysLeft,
        @Schema(description = "Automatic refill rule of the product. Null when there is none.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        StockRuleDetailsDTO rule,
        @Schema(description = "Batches in the fridge.", requiredMode = Schema.RequiredMode.REQUIRED)
        List<BatchDTO> batches) {
}
