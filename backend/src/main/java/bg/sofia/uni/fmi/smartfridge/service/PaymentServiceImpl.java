package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.exception.payment.PaymentDeclinedException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.WalletNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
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
import bg.sofia.uni.fmi.smartfridge.service.contract.PaymentService;
import bg.sofia.uni.fmi.smartfridge.service.provider.PaymentProvider;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.UUID;

@Service
public class PaymentServiceImpl implements PaymentService {

    private final WalletRepository wallets;
    private final PaymentRepository payments;
    private final PaymentProvider provider;
    private final HouseholdGuard guard;
    private final JournalService journal;
    private final Clock clock;

    public PaymentServiceImpl(WalletRepository wallets, PaymentRepository payments, PaymentProvider provider,
                              HouseholdGuard guard, JournalService journal, Clock clock) {
        this.wallets = wallets;
        this.payments = payments;
        this.provider = provider;
        this.guard = guard;
        this.journal = journal;
        this.clock = clock;
    }

    @Transactional
    @Override
    public void topUp(AuthUser user, BigDecimal amount, String requestId) {
        user.requireOwner();
        guard.lock(user.householdId());
        String key = "household-" + user.householdId() + "-topup-" + requestId;
        if (payments.findByIdempotencyKey(key).isPresent()) {
            return;
        }
        Wallet wallet = wallet(user.householdId());
        wallet.setBalance(wallet.getBalance().add(amount));
        record(user.householdId(), null, PaymentOperation.TOP_UP, PaymentType.WALLET, amount, key, null);
        journal.audit(user.householdId(), user.name(), "Wallet top-up", TextUtils.money(amount), null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    @Override
    public void authorize(PurchaseOrder order, Policy policy) {
        BigDecimal amount = order.getTotal();
        String key = key(order, "authorize");
        order.setPaymentType(policy.getPaymentType());
        switch (policy.getPaymentType()) {
            case WALLET -> {
                Wallet wallet = wallet(order.getHouseholdId());
                if (wallet.available().compareTo(amount) < 0) {
                    throw new PaymentDeclinedException(ExceptionMessages.Payment.insufficientWallet(
                            TextUtils.money(wallet.available()), TextUtils.money(amount)));
                }
                wallet.setHeld(wallet.getHeld().add(amount));
            }
            case CARD -> {
                if (policy.getCardToken() == null) {
                    throw new PaymentDeclinedException(ExceptionMessages.Payment.noCard());
                }
                order.setPaymentRef(provider.authorize(policy.getCardToken(), amount, key));
            }
            case CASH -> {
            }
        }
        record(order, PaymentOperation.AUTHORIZE, amount, key);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    @Override
    public void capture(PurchaseOrder order, BigDecimal charged) {
        String key = key(order, "capture");
        if (order.getPaymentType() == PaymentType.WALLET) {
            Wallet wallet = wallet(order.getHouseholdId());
            wallet.setHeld(wallet.getHeld().subtract(order.getTotal()));
            wallet.setBalance(wallet.getBalance().subtract(charged));
        } else if (order.getPaymentType() == PaymentType.CARD) {
            provider.capture(order.getPaymentRef(), charged, key);
        }
        record(order, PaymentOperation.CAPTURE, charged, key);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    @Override
    public void release(PurchaseOrder order) {
        String key = key(order, "void");
        if (order.getPaymentType() == PaymentType.WALLET) {
            Wallet wallet = wallet(order.getHouseholdId());
            wallet.setHeld(wallet.getHeld().subtract(order.getTotal()));
        } else if (order.getPaymentType() == PaymentType.CARD) {
            provider.release(order.getPaymentRef(), key);
        }
        record(order, PaymentOperation.VOID, order.getTotal(), key);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    @Override
    public boolean isRefunded(PurchaseOrder order, String requestId) {
        return payments.findByIdempotencyKey(key(order, "refund-" + requestId)).isPresent();
    }

    @Transactional(propagation = Propagation.MANDATORY)
    @Override
    public void refund(PurchaseOrder order, BigDecimal amount, String requestId) {
        String key = key(order, "refund-" + requestId);
        if (order.getPaymentType() == PaymentType.WALLET) {
            Wallet wallet = wallet(order.getHouseholdId());
            wallet.setBalance(wallet.getBalance().add(amount));
        } else if (order.getPaymentType() == PaymentType.CARD) {
            provider.refund(order.getPaymentRef(), amount, key);
        }
        record(order, PaymentOperation.REFUND, amount, key);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    @Override
    public void recordDecline(PurchaseOrder order, PaymentType method, String message) {
        Payment payment = payment(order.getHouseholdId(), order.getId(), PaymentOperation.AUTHORIZE, method,
                order.getTotal(), key(order, "declined-" + order.getPaymentAttempts()), null);
        payment.setSucceeded(false);
        payment.setMessage(TextUtils.limit(message, 300));
        payments.save(payment);
    }

    private Wallet wallet(UUID householdId) {
        return wallets.findByHouseholdId(householdId).orElseThrow(() -> new WalletNotFoundException(ExceptionMessages.Payment.walletNotFound()));
    }

    private static String key(PurchaseOrder order, String operation) {
        return "order-" + order.getId() + "-" + operation;
    }

    private void record(PurchaseOrder order, PaymentOperation operation, BigDecimal amount, String key) {
        record(order.getHouseholdId(), order.getId(), operation, order.getPaymentType(), amount, key, order.getPaymentRef());
    }

    private void record(UUID householdId, UUID orderId, PaymentOperation operation, PaymentType method,
                        BigDecimal amount, String key, String reference) {
        payments.save(payment(householdId, orderId, operation, method, amount, key, reference));
    }

    private Payment payment(UUID householdId, UUID orderId, PaymentOperation operation, PaymentType method,
                            BigDecimal amount, String key, String reference) {
        Payment payment = new Payment();
        payment.setHouseholdId(householdId);
        payment.setOrderId(orderId);
        payment.setOperation(operation);
        payment.setMethod(method);
        payment.setAmount(amount);
        payment.setSucceeded(true);
        payment.setIdempotencyKey(key);
        payment.setProviderRef(reference);
        payment.setOccurredAt(clock.instant());
        return payment;
    }
}
