package bg.sofia.uni.fmi.smartfridge.dto.output.shopping;

import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * A product a merchant can deliver, and what all needed packs of it cost there.
 */
@Schema(description = "Response body containing a product a merchant can deliver.")
public record QuoteLineDTO(
        @Schema(description = "Name of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        String product,
        @Schema(description = "Brand of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        String brand,
        @Schema(description = "Price of all needed packs, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal cost) {

    public static QuoteLineDTO from(BasketPlanner.Pick pick) {
        return new QuoteLineDTO(pick.need().product().getName(), pick.offer().getBrand(), pick.cost());
    }
}
