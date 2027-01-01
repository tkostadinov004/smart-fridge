package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.TestData;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.PaymentDeclinedException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.WalletNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.order.OrderStatus;
import bg.sofia.uni.fmi.smartfridge.model.order.PurchaseOrder;
import bg.sofia.uni.fmi.smartfridge.model.payment.Payment;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentOperation;
import bg.sofia.uni.fmi.smartfridge.model.payment.PaymentType;
import bg.sofia.uni.fmi.smartfridge.model.payment.Wallet;
import bg.sofia.uni.fmi.smartfridge.model.policy.Policy;
import bg.sofia.uni.fmi.smartfridge.repository.PaymentRepository;
import bg.sofia.uni.fmi.smartfridge.repository.WalletRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.provider.PaymentProvider;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.MEMBER;
import static bg.sofia.uni.fmi.smartfridge.TestData.NOW;
import static bg.sofia.uni.fmi.smartfridge.TestData.ORDER_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.policy;
import static bg.sofia.uni.fmi.smartfridge.TestData.shop;
import static bg.sofia.uni.fmi.smartfridge.TestData.wallet;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class PaymentServiceImplTests {
    private static final String TOP_UP_KEY = "household-" + HOUSEHOLD_ID + "-topup-r1";

    @Mock
    private WalletRepository wallets;
    @Mock
    private PaymentRepository payments;
    @Mock
    private PaymentProvider provider;
    @Mock
    private HouseholdGuard guard;
    @Mock
    private JournalService journal;

    private PaymentServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PaymentServiceImpl(wallets, payments, provider, guard, journal, CLOCK);
    }

    @Test
    void testTopUp_ThrowsForMember() {
        assertThatThrownBy(() -> service.topUp(MEMBER, BigDecimal.TEN, "r1"))
                .hasMessage(ExceptionMessages.Auth.ownerOnly())
                .isExactlyInstanceOf(NotHouseholdOwnerException.class);

        verifyNoInteractions(wallets, payments);
    }

    @Test
    void testTopUp_IgnoresRepeatedRequest() {
        when(payments.findByIdempotencyKey(TOP_UP_KEY)).thenReturn(Optional.of(new Payment()));

        service.topUp(OWNER, BigDecimal.TEN, "r1");

        verify(payments, never()).save(any());
        verifyNoInteractions(wallets, journal);
    }

    @Test
    void testTopUp_ThrowsWhenWalletIsMissing() {
        when(payments.findByIdempotencyKey(TOP_UP_KEY)).thenReturn(Optional.empty());
        when(wallets.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.topUp(OWNER, BigDecimal.TEN, "r1"))
                .hasMessage(ExceptionMessages.Payment.walletNotFound())
                .isExactlyInstanceOf(WalletNotFoundException.class);
    }

    @Test
    void testTopUp_AddsMoneyToWallet() {
        Wallet wallet = wallet("5", "0");
        when(payments.findByIdempotencyKey(TOP_UP_KEY)).thenReturn(Optional.empty());
        when(wallets.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(wallet));

        service.topUp(OWNER, BigDecimal.TEN, "r1");

        assertThat(wallet.getBalance()).isEqualByComparingTo("15");
        verify(guard, times(1)).lock(HOUSEHOLD_ID);
        Payment payment = savedPayment();
        assertEquals(PaymentOperation.TOP_UP, payment.getOperation());
        assertEquals(PaymentType.WALLET, payment.getMethod());
        assertNull(payment.getOrderId());
        assertThat(payment.getAmount()).isEqualByComparingTo("10");
        assertEquals(TOP_UP_KEY, payment.getIdempotencyKey());
        verify(journal, times(1)).audit(HOUSEHOLD_ID, OWNER.name(), "Wallet top-up", "10,00 €", null);
    }

    @Test
    void testAuthorize_ThrowsWhenWalletHasNotEnough() {
        PurchaseOrder order = orderFor("6");
        when(wallets.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(wallet("10", "5")));

        assertThatThrownBy(() -> service.authorize(order, policy()))
                .hasMessage(ExceptionMessages.Payment.insufficientWallet("5,00 €", "6,00 €"))
                .isExactlyInstanceOf(PaymentDeclinedException.class);

        verify(payments, never()).save(any());
    }

    @Test
    void testAuthorize_HoldsAmountInWallet() {
        PurchaseOrder order = orderFor("5");
        Wallet wallet = wallet("10", "5");
        when(wallets.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(wallet));

        service.authorize(order, policy());

        assertThat(wallet.getHeld()).isEqualByComparingTo("10");
        assertThat(wallet.getBalance()).isEqualByComparingTo("10");
        assertEquals(PaymentType.WALLET, order.getPaymentType());
        Payment payment = savedPayment();
        assertEquals(PaymentOperation.AUTHORIZE, payment.getOperation());
        assertEquals(ORDER_ID, payment.getOrderId());
        assertEquals("order-" + ORDER_ID + "-authorize", payment.getIdempotencyKey());
        assertTrue(payment.isSucceeded());
        assertEquals(NOW, payment.getOccurredAt());
    }

    @Test
    void testAuthorize_ThrowsWhenNoCardIsAdded() {
        Policy policy = policy();
        policy.setPaymentType(PaymentType.CARD);

        assertThatThrownBy(() -> service.authorize(orderFor("5"), policy))
                .hasMessage(ExceptionMessages.Payment.noCard())
                .isExactlyInstanceOf(PaymentDeclinedException.class);

        verifyNoInteractions(provider);
    }

    @Test
    void testAuthorize_HoldsAmountOnCard() {
        PurchaseOrder order = orderFor("5");
        Policy policy = policy();
        policy.setPaymentType(PaymentType.CARD);
        policy.setCardToken("tok");
        when(provider.authorize("tok", order.getTotal(), "order-" + ORDER_ID + "-authorize")).thenReturn("ref");

        service.authorize(order, policy);

        assertEquals(PaymentType.CARD, order.getPaymentType());
        assertEquals("ref", order.getPaymentRef());
        assertEquals("ref", savedPayment().getProviderRef());
        verifyNoInteractions(wallets);
    }

    @Test
    void testAuthorize_CashOnlyRecordsPayment() {
        PurchaseOrder order = orderFor("5");
        Policy policy = policy();
        policy.setPaymentType(PaymentType.CASH);

        service.authorize(order, policy);

        assertEquals(PaymentType.CASH, savedPayment().getMethod());
        verifyNoInteractions(wallets, provider);
    }

    @Test
    void testCapture_ChargesWalletAndReleasesRest() {
        PurchaseOrder order = orderFor("10");
        Wallet wallet = wallet("50", "10");
        when(wallets.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(wallet));

        service.capture(order, new BigDecimal("8"));

        assertThat(wallet.getHeld()).isEqualByComparingTo("0");
        assertThat(wallet.getBalance()).isEqualByComparingTo("42");
        Payment payment = savedPayment();
        assertEquals(PaymentOperation.CAPTURE, payment.getOperation());
        assertThat(payment.getAmount()).isEqualByComparingTo("8");
        assertEquals("order-" + ORDER_ID + "-capture", payment.getIdempotencyKey());
    }

    @Test
    void testCapture_ChargesCard() {
        PurchaseOrder order = cardOrder();

        service.capture(order, new BigDecimal("8"));

        verify(provider, times(1)).capture("ref", new BigDecimal("8"), "order-" + ORDER_ID + "-capture");
        verifyNoInteractions(wallets);
    }

    @Test
    void testRelease_ReleasesWalletHold() {
        PurchaseOrder order = orderFor("10");
        Wallet wallet = wallet("50", "15");
        when(wallets.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(wallet));

        service.release(order);

        assertThat(wallet.getHeld()).isEqualByComparingTo("5");
        assertThat(wallet.getBalance()).isEqualByComparingTo("50");
        Payment payment = savedPayment();
        assertEquals(PaymentOperation.VOID, payment.getOperation());
        assertEquals("order-" + ORDER_ID + "-void", payment.getIdempotencyKey());
    }

    @Test
    void testRelease_ReleasesCardHold() {
        service.release(cardOrder());

        verify(provider, times(1)).release("ref", "order-" + ORDER_ID + "-void");
    }

    @Test
    void testIsRefunded_ChecksRefundKey() {
        PurchaseOrder order = orderFor("10");
        when(payments.findByIdempotencyKey("order-" + ORDER_ID + "-refund-r1")).thenReturn(Optional.of(new Payment()));
        when(payments.findByIdempotencyKey("order-" + ORDER_ID + "-refund-r2")).thenReturn(Optional.empty());

        assertTrue(service.isRefunded(order, "r1"));
        assertFalse(service.isRefunded(order, "r2"));
    }

    @Test
    void testRefund_ReturnsMoneyToWallet() {
        Wallet wallet = wallet("50", "0");
        when(wallets.findByHouseholdId(HOUSEHOLD_ID)).thenReturn(Optional.of(wallet));

        service.refund(orderFor("10"), new BigDecimal("4"), "r1");

        assertThat(wallet.getBalance()).isEqualByComparingTo("54");
        Payment payment = savedPayment();
        assertEquals(PaymentOperation.REFUND, payment.getOperation());
        assertEquals("order-" + ORDER_ID + "-refund-r1", payment.getIdempotencyKey());
    }

    @Test
    void testRefund_ReturnsMoneyToCard() {
        service.refund(cardOrder(), new BigDecimal("4"), "r1");

        verify(provider, times(1)).refund("ref", new BigDecimal("4"), "order-" + ORDER_ID + "-refund-r1");
    }

    @Test
    void testRecordDecline_SavesFailedAttempt() {
        PurchaseOrder order = orderFor("10");
        order.setPaymentAttempts(2);

        service.recordDecline(order, PaymentType.CARD, "m".repeat(400));

        Payment payment = savedPayment();
        assertFalse(payment.isSucceeded());
        assertEquals(PaymentOperation.AUTHORIZE, payment.getOperation());
        assertEquals(PaymentType.CARD, payment.getMethod());
        assertEquals("order-" + ORDER_ID + "-declined-2", payment.getIdempotencyKey());
        assertEquals(300, payment.getMessage().length());
    }

    private static PurchaseOrder orderFor(String total) {
        PurchaseOrder order = TestData.order(ORDER_ID, shop(), OrderStatus.SCHEDULED);
        order.setTotal(new BigDecimal(total));
        return order;
    }

    private static PurchaseOrder cardOrder() {
        PurchaseOrder order = orderFor("10");
        order.setPaymentType(PaymentType.CARD);
        order.setPaymentRef("ref");
        return order;
    }

    private Payment savedPayment() {
        ArgumentCaptor<Payment> captor = ArgumentCaptor.forClass(Payment.class);
        verify(payments, times(1)).save(captor.capture());
        assertEquals(HOUSEHOLD_ID, captor.getValue().getHouseholdId());
        return captor.getValue();
    }
}
