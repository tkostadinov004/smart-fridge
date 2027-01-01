package bg.sofia.uni.fmi.smartfridge.model.common;

import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.id.uuid.UuidValueGenerator;

import java.security.SecureRandom;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Generates version 7 UUIDs, which start with the current time. Every id is greater than the previous one, so sorting
 * by id is sorting by creation.
 */
public class UuidV7 implements UuidValueGenerator {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int COUNTER_BITS = 12;
    private static final AtomicLong LAST = new AtomicLong();

    @Override
    public UUID generateUuid(SharedSessionContractImplementor session) {
        return next();
    }

    /**
     * Returns the next id.
     *
     * @return a version 7 {@link UUID}, greater than all earlier ones
     */
    public static UUID next() {
        long now = System.currentTimeMillis() << COUNTER_BITS;
        long value = LAST.updateAndGet(last -> Math.max(last + 1, now));
        long high = (value >>> COUNTER_BITS) << 16 | 0x7000L | (value & 0xFFFL);
        long low = (RANDOM.nextLong() & 0x3FFFFFFFFFFFFFFFL) | 0x8000000000000000L;
        return new UUID(high, low);
    }
}
