package bg.sofia.uni.fmi.smartfridge.service.provider;

import bg.sofia.uni.fmi.smartfridge.exception.payment.InvalidCardException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.PaymentDeclinedException;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class SimulatedPaymentProviderTests {
    private final SimulatedPaymentProvider provider = new SimulatedPaymentProvider();

    @Test
    void testRegister_ThrowsOnMissingCard() {
        assertThatThrownBy(() -> provider.register(null))
                .hasMessage(ExceptionMessages.Payment.unknownCard())
                .isExactlyInstanceOf(InvalidCardException.class);
    }

    @Test
    void testRegister_ThrowsOnUnknownCard() {
        assertThatThrownBy(() -> provider.register("gold"))
                .hasMessage(ExceptionMessages.Payment.unknownCard())
                .isExactlyInstanceOf(InvalidCardException.class);
    }

    @Test
    void testRegister_ReturnsTokenAndLabel() {
        PaymentProvider.Card card = provider.register("ok");

        assertTrue(card.token().startsWith("tok_ok_"));
        assertEquals("Test card •••• 4242", card.label());
    }

    @Test
    void testAuthorize_ThrowsForDecliningCard() {
        String token = provider.register("declined").token();

        assertThatThrownBy(() -> provider.authorize(token, BigDecimal.ONE, "key"))
                .hasMessage(ExceptionMessages.Payment.cardDeclined())
                .isExactlyInstanceOf(PaymentDeclinedException.class);
    }

    @Test
    void testAuthorize_ThrowsForLimitedCardOverLimit() {
        String token = provider.register("limited").token();

        assertThatThrownBy(() -> provider.authorize(token, new BigDecimal("20.01"), "key"))
                .hasMessage(ExceptionMessages.Payment.insufficientCard("20,01 €"))
                .isExactlyInstanceOf(PaymentDeclinedException.class);
    }

    @Test
    void testAuthorize_LimitedCardPaysUpToLimit() {
        String token = provider.register("limited").token();

        assertEquals("sim_key", provider.authorize(token, new BigDecimal("20"), "key"));
    }

    @Test
    void testAuthorize_ReturnsReferenceFromKey() {
        String token = provider.register("ok").token();

        assertEquals("sim_order-1-authorize", provider.authorize(token, new BigDecimal("500"), "order-1-authorize"));
    }
}
