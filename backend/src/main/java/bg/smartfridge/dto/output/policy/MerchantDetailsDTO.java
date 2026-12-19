package bg.smartfridge.dto.output.policy;

import bg.smartfridge.model.merchant.Merchant;

import java.math.BigDecimal;

/**
 * A merchant and its delivery terms.
 */
public record MerchantDetailsDTO(
        Long id,
        String name,
        BigDecimal deliveryFee,
        BigDecimal freeDeliveryFrom,
        BigDecimal minOrder,
        int deliveryHours) {

    public static MerchantDetailsDTO from(Merchant merchant) {
        return new MerchantDetailsDTO(merchant.getId(), merchant.getName(), merchant.getDeliveryFee(),
                merchant.getFreeDeliveryFrom(), merchant.getMinOrder(), merchant.getDeliveryHours());
    }
}
