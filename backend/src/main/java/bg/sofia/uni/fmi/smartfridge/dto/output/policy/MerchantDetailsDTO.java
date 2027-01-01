package bg.sofia.uni.fmi.smartfridge.dto.output.policy;

import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A merchant and its delivery terms.
 */
@Schema(description = "Response body containing information about a merchant and its delivery terms.")
public record MerchantDetailsDTO(
        @Schema(description = "UUID of the merchant.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "Name of the merchant.", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,
        @Schema(description = "Delivery fee, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal deliveryFee,
        @Schema(description = "Price of the products from which delivery is free, in euro.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal freeDeliveryFrom,
        @Schema(description = "Minimum price of the products in an order, without the delivery fee, in euro.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal minOrder,
        @Schema(description = "Delivery time, in hours.", requiredMode = Schema.RequiredMode.REQUIRED)
        int deliveryHours) {

    public static MerchantDetailsDTO from(Merchant merchant) {
        return new MerchantDetailsDTO(merchant.getId(), merchant.getName(), merchant.getDeliveryFee(),
                merchant.getFreeDeliveryFrom(), merchant.getMinOrder(), merchant.getDeliveryHours());
    }
}
