package bg.sofia.uni.fmi.smartfridge.dto.output.payment;

import bg.sofia.uni.fmi.smartfridge.model.payment.Wallet;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/**
 * Wallet balance, the amount held for open orders and what is left.
 */
@Schema(description = "Response body containing the wallet of a household.")
public record WalletDTO(
        @Schema(description = "Balance, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal balance,
        @Schema(description = "Amount held for open orders, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal held,
        @Schema(description = "Balance without the held amount, in euro.", requiredMode = Schema.RequiredMode.REQUIRED)
        BigDecimal available) {

    public static WalletDTO from(Wallet wallet) {
        return new WalletDTO(wallet.getBalance(), wallet.getHeld(), wallet.available());
    }
}
