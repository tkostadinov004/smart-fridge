package bg.sofia.uni.fmi.smartfridge.utils.messages;

/**
 * Messages of the bean validation constraints on the input DTOs. They must be compile-time constants.
 */
public final class ValidationConstants {
    public static final String QUANTITY_RANGE = "Enter a quantity between 0.001 and 1000.";
    public static final String MONEY_RANGE = "Enter an amount between 0 and 10,000 €.";
    public static final String CONFIRM_PASSWORD = "Confirm with your password.";
    public static final String NULL_PRODUCT = "Choose a product.";

    private ValidationConstants() {
    }

    public static final class Auth {
        public static final String BLANK_NAME = "Enter a name.";
        public static final String BLANK_EMAIL = "Enter an email.";
        public static final String INVALID_EMAIL = "The email does not look valid.";
        public static final String EMAIL_REGEX = "[^@\\s]+@[^@\\s]+\\.[^@\\s]+";
        public static final String BLANK_PASSWORD = "Enter a password.";
        public static final String LENGTH_PASSWORD = "The password must be at least 8 characters long.";

        private Auth() {
        }
    }

    public static final class Household {
        public static final String BLANK_NAME = "Enter a name.";
        public static final String BLANK_ADDRESS = "Enter an address.";

        private Household() {
        }
    }

    public static final class Product {
        public static final String BLANK_NAME = "Enter the product name.";
        public static final String NULL_CATEGORY = "Choose a category.";
        public static final String UNIT_REGEX = "l|kg|pcs";
        public static final String INVALID_UNIT = "Choose a unit.";

        private Product() {
        }
    }

    public static final class StockRule {
        public static final String NULL_MIN_QUANTITY = "Enter a minimum.";
        public static final String NULL_REFILL_AMOUNT = "Enter a refill quantity.";

        private StockRule() {
        }
    }

    public static final class Payment {
        public static final String NULL_METHOD = "Choose a payment method.";
        public static final String NULL_AMOUNT = "Enter an amount.";
        public static final String MIN_TOP_UP = "The minimum amount is 1 €.";
        public static final String MAX_TOP_UP = "The maximum amount is 1000 €.";
        public static final String TOP_UP_DIGITS = "The amount can have at most 2 decimal places.";

        private Payment() {
        }
    }

    public static final class Order {
        public static final String BLANK_REFUND_REASON = "Describe the reason.";

        private Order() {
        }
    }

    public static final class Shopping {
        public static final String MIN_ORDER_TOTAL = "The shopping amount must be at least 1 €.";

        private Shopping() {
        }
    }

    public static final class Recipe {
        public static final String BLANK_NAME = "Enter the recipe name.";
        public static final String NULL_INGREDIENT_PRODUCT = "Choose a product for each ingredient.";
        public static final String NO_INGREDIENTS = "Add at least one ingredient.";
        public static final String NULL_PLAN_DATE = "Choose a date.";

        private Recipe() {
        }
    }
}
