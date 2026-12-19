package bg.sofia.uni.fmi.smartfridge.dto.output.shopping;

import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner;

import java.math.BigDecimal;
import java.util.List;

/**
 * What one merchant would charge for the current shopping list.
 */
public record MerchantQuoteDTO(
        Long merchantId,
        String merchant,
        int found,
        List<String> missing,
        BigDecimal subtotal,
        BigDecimal fee,
        BigDecimal total,
        int deliveryHours,
        BigDecimal minOrder,
        boolean belowMinimum) {

    public static MerchantQuoteDTO from(BasketPlanner.Quote quote) {
        return new MerchantQuoteDTO(quote.merchant().getId(), quote.merchant().getName(), quote.picks().size(),
                quote.missing().stream().map(need -> need.product().getName()).toList(), quote.subtotal(),
                quote.fee(), quote.total(), quote.merchant().getDeliveryHours(), quote.merchant().getMinOrder(),
                quote.belowMinimum());
    }
}
