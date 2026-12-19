package bg.sofia.uni.fmi.smartfridge.utils;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class TextUtilsTests {
    @Test
    void testMoney_FormatsWithTwoDecimalsAndComma() {
        assertEquals("1,50 €", TextUtils.money(new BigDecimal("1.5")));
        assertEquals("0,00 €", TextUtils.money(BigDecimal.ZERO));
    }

    @Test
    void testMoney_RoundsHalfUp() {
        assertEquals("1,01 €", TextUtils.money(new BigDecimal("1.005")));
        assertEquals("1,00 €", TextUtils.money(new BigDecimal("1.004")));
    }

    @Test
    void testQuantity_StripsTrailingZeros() {
        assertEquals("1,5 l", TextUtils.quantity(new BigDecimal("1.500"), "l"));
    }

    @Test
    void testQuantity_KeepsWholeNumbersPlain() {
        assertEquals("100 g", TextUtils.quantity(new BigDecimal("100.00"), "g"));
    }

    @Test
    void testQuantity_FormatsZero() {
        assertEquals("0 kg", TextUtils.quantity(new BigDecimal("0.000"), "kg"));
    }

    @Test
    void testDate_FormatsWithLeadingZeros() {
        assertEquals("05.03.2026", TextUtils.date(LocalDate.of(2026, 3, 5)));
    }

    @Test
    void testSentence_AddsFullStop() {
        assertEquals("Done.", TextUtils.sentence("Done"));
    }

    @Test
    void testSentence_KeepsExistingFullStop() {
        assertEquals("Done.", TextUtils.sentence("Done."));
    }

    @Test
    void testLimit_KeepsTextThatFits() {
        assertEquals("abcdef", TextUtils.limit("abcdef", 6));
        assertEquals("abcdef", TextUtils.limit("abcdef", 10));
    }

    @Test
    void testLimit_CutsLongTextWithEllipsis() {
        String limited = TextUtils.limit("abcdef", 4);

        assertEquals("abc…", limited);
        assertEquals(4, limited.length());
    }
}
