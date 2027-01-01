package bg.sofia.uni.fmi.smartfridge.model.common;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

public class UuidV7Tests {

    @Test
    void testNext_IsVersion7AndAlwaysIncreases() {
        List<UUID> ids = Stream.generate(UuidV7::next).limit(20_000).toList();

        assertThat(ids).allMatch(id -> id.version() == 7 && id.variant() == 2);
        assertThat(ids.stream().map(UUID::toString).toList()).isSorted().doesNotHaveDuplicates();
        assertThat(ids.get(0).getMostSignificantBits() >>> 16)
                .isBetween(System.currentTimeMillis() - 60_000, System.currentTimeMillis() + 60_000);
    }
}
