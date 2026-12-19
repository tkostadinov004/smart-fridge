package bg.smartfridge.dto.output.payment;

import bg.smartfridge.model.payment.Wallet;

import java.math.BigDecimal;

/**
 * Wallet balance, the amount held for open orders and what is left.
 */
public record WalletDTO(
        BigDecimal balance,
        BigDecimal held,
        BigDecimal available) {

    public static WalletDTO from(Wallet wallet) {
        return new WalletDTO(wallet.getBalance(), wallet.getHeld(), wallet.available());
    }
}
