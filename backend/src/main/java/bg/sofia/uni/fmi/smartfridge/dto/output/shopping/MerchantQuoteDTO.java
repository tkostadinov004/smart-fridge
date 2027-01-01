package bg.sofia.uni.fmi.smartfridge.dto.output.shopping;

import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * What one merchant would charge for the current shopping list.
 */
@Schema(description = "Response body containing what one merchant would charge for the current shopping list.")
public record MerchantQuoteDTO(
        @Schema(description = "UUID of the merchant.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID merchantId,
        @Schema(description = "Name of the merchant.", requiredMode = Schema.RequiredMode.REQUIRED)
        String merchant,
        @Schema(description = "Number of products the merchant can deliver.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        int found,
        @Schema(description = "Products the merchant can deliver.", requiredMode = Schema.RequiredMode.REQUIRED)
        List<QuoteLineDTO> available,
        @Schema(description = "Names of the products the merchant cannot deliver.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<String> missing,
        @Schema(description = "Price of the products, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal subtotal,
        @Schema(description = "Delivery fee, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal fee,
        @Schema(description = "Total with delivery, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal total,
        @Schema(description = "Delivery time, in hours.", requiredMode = Schema.RequiredMode.REQUIRED)
        int deliveryHours,
        @Schema(description = "Minimum price of the products in an order, without the delivery fee, in euro.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal minOrder,
        @Schema(description = "Indicates whether the price of the products is below the minimum order.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        boolean belowMinimum) {

    public static MerchantQuoteDTO from(BasketPlanner.Quote quote) {
        return new MerchantQuoteDTO(quote.merchant().getId(), quote.merchant().getName(), quote.picks().size(),
                quote.picks().stream().map(QuoteLineDTO::from).toList(),
                quote.missing().stream().map(need -> need.product().getName()).toList(), quote.subtotal(),
                quote.fee(), quote.total(), quote.merchant().getDeliveryHours(), quote.merchant().getMinOrder(),
                quote.belowMinimum());
    }
}
