package bg.sofia.uni.fmi.smartfridge.utils.messages;

import java.util.UUID;

import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;

/**
 * Messages of the exceptions thrown by the services. They are shown to the user as they are.
 */
public final class ExceptionMessages {
    private static final String NOT_FOUND = "%s does not exist or does not belong to your household.";
    private static final String DATE_IN_THE_PAST = "Choose today or a future date.";
    private static final String INVALID_DATA = "Check the entered data.";
    private static final String UNREADABLE_REQUEST = "The request has a missing or invalid field.";
    private static final String CONCURRENT_MODIFICATION = "The record was changed in the meantime. Please try again.";

    private ExceptionMessages() {
    }

    public static String dateInThePast() {
        return DATE_IN_THE_PAST;
    }

    public static String invalidData() {
        return INVALID_DATA;
    }

    public static String unreadableRequest() {
        return UNREADABLE_REQUEST;
    }

    public static String concurrentModification() {
        return CONCURRENT_MODIFICATION;
    }

    public static final class Auth {
        private static final String SESSION_EXPIRED = "Your session has expired. Please log in again.";
        private static final String WRONG_CREDENTIALS = "Incorrect email or password.";
        private static final String ACCOUNT_NOT_FOUND = "This account no longer exists.";
        private static final String WRONG_PASSWORD = "Incorrect password. The change was not saved.";
        private static final String OWNER_ONLY = "Only the household owner can do this.";

        private Auth() {
        }

        public static String sessionExpired() {
            return SESSION_EXPIRED;
        }

        public static String wrongCredentials() {
            return WRONG_CREDENTIALS;
        }

        public static String accountNotFound() {
            return ACCOUNT_NOT_FOUND;
        }

        public static String wrongPassword() {
            return WRONG_PASSWORD;
        }

        public static String ownerOnly() {
            return OWNER_ONLY;
        }
    }

    public static final class User {
        private static final String USER_ALREADY_EXISTS = "An account with this email already exists. Please log in with it.";

        private User() {
        }

        public static String userAlreadyExists() {
            return USER_ALREADY_EXISTS;
        }
    }

    public static final class Household {
        private static final String INVALID_INVITE_CODE = "No household found with this code.";
        private static final String MISSING_DETAILS = "Enter a household name and a delivery address.";

        private Household() {
        }

        public static String householdNotFound() {
            return NOT_FOUND.formatted("Household");
        }

        public static String invalidInviteCode() {
            return INVALID_INVITE_CODE;
        }

        public static String missingDetails() {
            return MISSING_DETAILS;
        }
    }

    public static final class Notification {
        private Notification() {
        }

        public static String notificationNotFound() {
            return NOT_FOUND.formatted("Notification");
        }
    }

    public static final class Product {
        private static final String PRODUCT_ALREADY_EXISTS = "\"%s\" is already in the catalog.";

        private Product() {
        }

        public static String productNotFound() {
            return NOT_FOUND.formatted("Product");
        }

        public static String productAlreadyExists(String name) {
            return PRODUCT_ALREADY_EXISTS.formatted(name);
        }
    }

    public static final class Fridge {
        private static final String NOT_IN_FRIDGE = "This product is no longer in the fridge.";
        private static final String NOT_ENOUGH = "The fridge only has %s of \"%s\".";

        private Fridge() {
        }

        public static String batchNotFound() {
            return NOT_FOUND.formatted("Batch");
        }

        public static String notInFridge() {
            return NOT_IN_FRIDGE;
        }

        public static String notEnough(String available, String product) {
            return NOT_ENOUGH.formatted(available, product);
        }
    }

    public static final class Order {
        private static final String ALREADY_CANCELLED = "Order #%s has already been cancelled.";
        private static final String NOT_PAID = "The order has not been paid yet and cannot be received.";
        private static final String INVALID_DELIVERED_PACKS = "The delivered quantity of \"%s\" must be between 0 and %d.";
        private static final String ALREADY_SENT = "The order has already been sent and cannot be cancelled.";
        private static final String REFUND_NOT_DELIVERED = "Refunds are only possible for delivered orders.";
        private static final String TOO_MANY_RETURNED = "For \"%s\" at most %d packs can be returned.";
        private static final String NOTHING_TO_REFUND = "Select at least one product to return.";
        private static final String ALREADY_PAID = "The order has already been paid and cannot be changed.";
        private static final String EMPTY_ORDER = "The order must contain at least one product. If you do not want it, cancel it.";
        private static final String BELOW_MINIMUM = "The minimum order at %s is %s.";
        private static final String OUT_OF_STOCK = "%s no longer has enough of \"%s\" (%s).";

        private Order() {
        }

        public static String orderNotFound() {
            return NOT_FOUND.formatted("Order");
        }

        public static String alreadyCancelled(UUID orderId) {
            return ALREADY_CANCELLED.formatted(TextUtils.orderCode(orderId));
        }

        public static String notPaid() {
            return NOT_PAID;
        }

        public static String invalidDeliveredPacks(String product, int packs) {
            return INVALID_DELIVERED_PACKS.formatted(product, packs);
        }

        public static String alreadySent() {
            return ALREADY_SENT;
        }

        public static String refundNotDelivered() {
            return REFUND_NOT_DELIVERED;
        }

        public static String tooManyReturned(String product, int left) {
            return TOO_MANY_RETURNED.formatted(product, left);
        }

        public static String nothingToRefund() {
            return NOTHING_TO_REFUND;
        }

        public static String alreadyPaid() {
            return ALREADY_PAID;
        }

        public static String emptyOrder() {
            return EMPTY_ORDER;
        }

        public static String belowMinimum(String merchant, String minOrder) {
            return BELOW_MINIMUM.formatted(merchant, minOrder);
        }

        public static String outOfStock(String merchant, String product, String brand) {
            return OUT_OF_STOCK.formatted(merchant, product, brand);
        }
    }

    public static final class Payment {
        private static final String INSUFFICIENT_WALLET = "The wallet has %s, but the order is for %s.";
        private static final String NO_CARD = "No card has been added.";
        private static final String UNKNOWN_CARD = "Choose one of the test cards.";
        private static final String CARD_DECLINED = "The bank declined the card payment.";
        private static final String INSUFFICIENT_CARD = "The card has insufficient funds for %s.";

        private Payment() {
        }

        public static String walletNotFound() {
            return NOT_FOUND.formatted("Wallet");
        }

        public static String insufficientWallet(String available, String amount) {
            return INSUFFICIENT_WALLET.formatted(available, amount);
        }

        public static String noCard() {
            return NO_CARD;
        }

        public static String unknownCard() {
            return UNKNOWN_CARD;
        }

        public static String cardDeclined() {
            return CARD_DECLINED;
        }

        public static String insufficientCard(String amount) {
            return INSUFFICIENT_CARD.formatted(amount);
        }
    }

    public static final class Policy {
        private static final String UNKNOWN_MERCHANT = "Unknown merchant.";
        private static final String TARGET_NOT_ABOVE_MINIMUM = "The target quantity must be greater than the minimum.";
        private static final String MISSING_REFILL_AMOUNT = "Enter how much to add with each order.";

        private Policy() {
        }

        public static String policyNotFound() {
            return NOT_FOUND.formatted("Policy");
        }

        public static String unknownMerchant() {
            return UNKNOWN_MERCHANT;
        }

        public static String targetNotAboveMinimum() {
            return TARGET_NOT_ABOVE_MINIMUM;
        }

        public static String missingRefillAmount() {
            return MISSING_REFILL_AMOUNT;
        }
    }

    public static final class Recipe {
        private static final String DUPLICATE_INGREDIENT = "\"%s\" was added twice.";
        private static final String NO_PLAN_TARGET = "Choose a recipe or a product with a quantity.";
        private static final String MISSING_INGREDIENTS = "For \"%s\" the following are missing: %s.";

        private Recipe() {
        }

        public static String recipeNotFound() {
            return NOT_FOUND.formatted("Recipe");
        }

        public static String planNotFound() {
            return NOT_FOUND.formatted("Plan");
        }

        public static String duplicateIngredient(String product) {
            return DUPLICATE_INGREDIENT.formatted(product);
        }

        public static String noPlanTarget() {
            return NO_PLAN_TARGET;
        }

        public static String missingIngredients(String recipe, String missing) {
            return MISSING_INGREDIENTS.formatted(recipe, missing);
        }
    }

    public static final class Shopping {
        private static final String ALREADY_ORDERED = "The product is already in order #%s. Remove it from there.";
        private static final String EMPTY_LIST = "Nothing to order: the list is empty.";
        private static final String NO_MERCHANT = "No allowed merchant can fulfil the list. Add products or allow more merchants.";
        private static final String BUDGET_TOO_LOW = "With %s no order can be fulfilled. Increase the amount.";

        private static final String MERCHANT_NOT_ALLOWED = "This shop is not among the allowed merchants.";
        private static final String MERCHANT_CANNOT_FULFIL = "%s cannot take this order. Its minimum is %s and it may not have the products.";

        private Shopping() {
        }

        public static String shoppingItemNotFound() {
            return NOT_FOUND.formatted("Shopping list item");
        }

        public static String alreadyOrdered(UUID orderId) {
            return ALREADY_ORDERED.formatted(TextUtils.orderCode(orderId));
        }

        public static String emptyList() {
            return EMPTY_LIST;
        }

        public static String noMerchant() {
            return NO_MERCHANT;
        }

        public static String merchantNotAllowed() {
            return MERCHANT_NOT_ALLOWED;
        }

        public static String merchantCannotFulfil(String merchant, String minOrder) {
            return MERCHANT_CANNOT_FULFIL.formatted(merchant, minOrder);
        }

        public static String budgetTooLow(String maxTotal) {
            return BUDGET_TOO_LOW.formatted(maxTotal);
        }
    }
}
