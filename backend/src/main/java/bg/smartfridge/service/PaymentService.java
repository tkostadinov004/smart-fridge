package bg.smartfridge.service;

import bg.smartfridge.domain.Payment;
import bg.smartfridge.domain.PaymentOperation;
import bg.smartfridge.domain.PaymentType;
import bg.smartfridge.domain.Policy;
import bg.smartfridge.domain.PurchaseOrder;
import bg.smartfridge.domain.Wallet;
import bg.smartfridge.repo.PaymentRepository;
import bg.smartfridge.repo.WalletRepository;
import bg.smartfridge.security.AuthUser;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;

/**
 * Движение на пари по поръчка: блокиране, таксуване, освобождаване, връщане. Всяка операция се записва с уникален
 * ключ. Ако същата операция опита да се запише втори път, базата отказва и цялата транзакция се отменя.
 */
@Service
public class PaymentService {

    private final WalletRepository wallets;
    private final PaymentRepository payments;
    private final PaymentProvider provider;
    private final HouseholdGuard guard;
    private final JournalService journal;
    private final Clock clock;

    public PaymentService(WalletRepository wallets, PaymentRepository payments, PaymentProvider provider,
                          HouseholdGuard guard, JournalService journal, Clock clock) {
        this.wallets = wallets;
        this.payments = payments;
        this.provider = provider;
        this.guard = guard;
        this.journal = journal;
        this.clock = clock;
    }

    /** Зарежда портфейла. Повторена заявка със същия requestId не добавя сумата втори път. */
    @Transactional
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
        journal.audit(user.householdId(), user.name(), "Зареждане на портфейла", Texts.money(amount), null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void authorize(PurchaseOrder order, Policy policy) {
        BigDecimal amount = order.getTotal();
        String key = key(order, "authorize");
        order.setPaymentType(policy.getPaymentType());
        switch (policy.getPaymentType()) {
            case WALLET -> {
                Wallet wallet = wallet(order.getHouseholdId());
                if (wallet.available().compareTo(amount) < 0) {
                    throw new PaymentDeclinedException("В портфейла има " + Texts.money(wallet.available())
                            + ", а поръчката е за " + Texts.money(amount) + ".");
                }
                wallet.setHeld(wallet.getHeld().add(amount));
            }
            case CARD -> {
                if (policy.getCardToken() == null) {
                    throw new PaymentDeclinedException("Няма добавена карта.");
                }
                order.setPaymentRef(provider.authorize(policy.getCardToken(), amount, key));
            }
            case CASH -> {
                // Плаща се при доставка, няма какво да се блокира.
            }
        }
        record(order, PaymentOperation.AUTHORIZE, amount, key);
    }

    /** Таксува реално доставеното и освобождава остатъка. */
    @Transactional(propagation = Propagation.MANDATORY)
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

    /** Дали връщането с този requestId вече е направено (повторно натискане или мрежов проблем). */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean isRefunded(PurchaseOrder order, String requestId) {
        return payments.findByIdempotencyKey(key(order, "refund-" + requestId)).isPresent();
    }

    @Transactional(propagation = Propagation.MANDATORY)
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

    /** Отказаният опит също остава в историята. Пише се в отделна транзакция, след отмяната на плащането. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void recordDecline(PurchaseOrder order, PaymentType method, String message) {
        Payment payment = payment(order.getHouseholdId(), order.getId(), PaymentOperation.AUTHORIZE, method,
                order.getTotal(), key(order, "declined-" + order.getPaymentAttempts()), null);
        payment.setSucceeded(false);
        payment.setMessage(Texts.limit(message, 300));
        payments.save(payment);
    }

    private Wallet wallet(Long householdId) {
        return wallets.findByHouseholdId(householdId).orElseThrow(() -> BusinessException.notFound("Портфейлът"));
    }

    private static String key(PurchaseOrder order, String operation) {
        return "order-" + order.getId() + "-" + operation;
    }

    private void record(PurchaseOrder order, PaymentOperation operation, BigDecimal amount, String key) {
        record(order.getHouseholdId(), order.getId(), operation, order.getPaymentType(), amount, key, order.getPaymentRef());
    }

    private void record(Long householdId, Long orderId, PaymentOperation operation, PaymentType method,
                        BigDecimal amount, String key, String reference) {
        payments.save(payment(householdId, orderId, operation, method, amount, key, reference));
    }

    private Payment payment(Long householdId, Long orderId, PaymentOperation operation, PaymentType method,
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
