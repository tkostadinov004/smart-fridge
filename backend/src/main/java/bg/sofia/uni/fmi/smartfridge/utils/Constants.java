package bg.sofia.uni.fmi.smartfridge.utils;

public final class Constants {
    /** Actor name of the audit entries and notifications created by the system itself. */
    public static final String SYSTEM_ACTOR = "System";
    /** After this many declined payments an order is cancelled. */
    public static final int MAX_PAYMENT_ATTEMPTS = 3;
    /** Issuer of the access tokens. */
    public static final String JWT_ISSUER = "smart-fridge";
    /** The shortest allowed secret for signing access tokens, in characters. */
    public static final int MIN_JWT_SECRET_LENGTH = 32;

    private Constants() {
    }
}
