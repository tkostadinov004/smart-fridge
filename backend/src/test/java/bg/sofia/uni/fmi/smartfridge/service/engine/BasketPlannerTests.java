package bg.sofia.uni.fmi.smartfridge.service.engine;

import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Offer;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static bg.sofia.uni.fmi.smartfridge.TestData.butter;
import static bg.sofia.uni.fmi.smartfridge.TestData.merchant;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.offer;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BasketPlannerTests {
    private static final Product MILK = milk();
    private static final Product BUTTER = butter();
    private static final Merchant SHOP = merchant(1L, "Shop", "3", "30", "5");
    private static final Merchant MARKET = merchant(2L, "Market", "2", "50", "5");

    private final BasketPlanner planner = new BasketPlanner();

    @Test
    void testDeliveryFee_ChargedBelowThreshold() {
        assertThat(BasketPlanner.deliveryFee(SHOP, new BigDecimal("29.99"))).isEqualByComparingTo("3");
    }

    @Test
    void testDeliveryFee_FreeFromThreshold() {
        assertThat(BasketPlanner.deliveryFee(SHOP, new BigDecimal("30"))).isEqualByComparingTo("0");
    }

    @Test
    void testQuotes_PicksCheapestOfferAndRoundsUpPacks() {
        Offer expensive = offer(1L, SHOP, MILK, "A", "1", "2", 10);
        Offer cheap = offer(2L, SHOP, MILK, "B", "1", "1.5", 10);

        BasketPlanner.Quote quote = planner.quotes(List.of(need(MILK, "2.5", Set.of(), 0)), List.of(expensive, cheap),
                List.of(SHOP)).get(0);

        assertEquals(1, quote.picks().size());
        assertSame(cheap, quote.picks().get(0).offer());
        assertEquals(3, quote.picks().get(0).packs());
        assertThat(quote.subtotal()).isEqualByComparingTo("4.5");
        assertThat(quote.fee()).isEqualByComparingTo("3");
        assertThat(quote.total()).isEqualByComparingTo("7.5");
    }

    @Test
    void testQuotes_OrdersAtLeastOnePack() {
        Offer offer = offer(1L, SHOP, MILK, "A", "1", "6", 10);

        BasketPlanner.Quote quote = planner.quotes(List.of(need(MILK, "0.2", Set.of(), 0)), List.of(offer),
                List.of(SHOP)).get(0);

        assertEquals(1, quote.picks().get(0).packs());
    }

    @Test
    void testQuotes_RespectsAcceptedBrands() {
        Offer accepted = offer(1L, SHOP, MILK, "A", "1", "2", 10);
        Offer cheaper = offer(2L, SHOP, MILK, "B", "1", "1", 10);

        BasketPlanner.Quote quote = planner.quotes(List.of(need(MILK, "1", Set.of("A"), 0)), List.of(accepted, cheaper),
                List.of(SHOP)).get(0);

        assertSame(accepted, quote.picks().get(0).offer());
    }

    @Test
    void testQuotes_ReportsNeedAsMissingWhenStockIsNotEnough() {
        Offer offer = offer(1L, SHOP, MILK, "A", "1", "2", 2);

        BasketPlanner.Quote quote = planner.quotes(List.of(need(MILK, "3", Set.of(), 0)), List.of(offer),
                List.of(SHOP)).get(0);

        assertTrue(quote.picks().isEmpty());
        assertEquals(1, quote.missing().size());
        assertFalse(quote.canOrder());
    }

    @Test
    void testQuotes_IgnoresOffersOfOtherMerchants() {
        Offer marketOffer = offer(1L, MARKET, MILK, "A", "1", "2", 10);

        BasketPlanner.Quote quote = planner.quotes(List.of(need(MILK, "3", Set.of(), 0)), List.of(marketOffer),
                List.of(SHOP)).get(0);

        assertEquals(SHOP, quote.merchant());
        assertEquals(1, quote.missing().size());
    }

    @Test
    void testQuotes_PutsQuotesThatCanBeOrderedFirst() {
        Offer shopOffer = offer(1L, SHOP, MILK, "A", "1", "2", 10);
        Offer marketOffer = offer(2L, MARKET, MILK, "A", "1", "1.5", 10);

        List<BasketPlanner.Quote> quotes = planner.quotes(List.of(need(MILK, "3", Set.of(), 0)),
                List.of(shopOffer, marketOffer), List.of(MARKET, SHOP));

        assertEquals(SHOP, quotes.get(0).merchant());
        assertTrue(quotes.get(0).canOrder());
        assertEquals(MARKET, quotes.get(1).merchant());
        assertTrue(quotes.get(1).belowMinimum());
    }

    @Test
    void testQuotes_PrefersFewerMissingThenCheaper() {
        List<Offer> offers = List.of(
                offer(1L, SHOP, MILK, "A", "1", "5", 10),
                offer(2L, SHOP, BUTTER, "A", "1", "5", 10),
                offer(3L, MARKET, MILK, "A", "1", "6", 10));

        List<BasketPlanner.Quote> quotes = planner.quotes(
                List.of(need(MILK, "1", Set.of(), 0), need(BUTTER, "1", Set.of(), 0)), offers, List.of(MARKET, SHOP));

        assertEquals(SHOP, quotes.get(0).merchant());
        assertEquals(MARKET, quotes.get(1).merchant());
    }

    @Test
    void testBest_EmptyWhenNoMerchantCanFulfil() {
        Offer offer = offer(1L, SHOP, MILK, "A", "1", "1", 10);

        assertTrue(planner.best(List.of(need(MILK, "1", Set.of(), 0)), List.of(offer), List.of(SHOP)).isEmpty());
    }

    @Test
    void testBest_ReturnsQuoteThatCanBeOrdered() {
        Offer offer = offer(1L, SHOP, MILK, "A", "1", "5", 10);

        Optional<BasketPlanner.Quote> best = planner.best(List.of(need(MILK, "1", Set.of(), 0)), List.of(offer),
                List.of(SHOP));

        assertTrue(best.isPresent());
        assertEquals(SHOP, best.get().merchant());
    }

    @Test
    void testBestWithin_DropsLeastImportantNeedsFirst() {
        Merchant noMinimum = merchant(3L, "Corner", "0", "0", "0");
        List<Offer> offers = List.of(
                offer(1L, noMinimum, MILK, "A", "1", "2", 10),
                offer(2L, noMinimum, BUTTER, "A", "1", "5", 10));
        BasketPlanner.Need milk = need(MILK, "1", Set.of(), 0);
        BasketPlanner.Need butter = need(BUTTER, "1", Set.of(), 1);

        Optional<BasketPlanner.Quote> quote = planner.bestWithin(List.of(milk, butter), offers, List.of(noMinimum),
                new BigDecimal("4"));

        assertTrue(quote.isPresent());
        assertEquals(1, quote.get().picks().size());
        assertSame(milk, quote.get().picks().get(0).need());
        assertEquals(List.of(butter), quote.get().missing());
        assertThat(quote.get().total()).isEqualByComparingTo("2");
    }

    @Test
    void testBestWithin_EmptyWhenNothingFits() {
        Merchant noMinimum = merchant(3L, "Corner", "0", "0", "0");
        Offer offer = offer(1L, noMinimum, MILK, "A", "1", "2", 10);

        assertTrue(planner.bestWithin(List.of(need(MILK, "1", Set.of(), 0)), List.of(offer), List.of(noMinimum),
                BigDecimal.ONE).isEmpty());
    }

    private static BasketPlanner.Need need(Product product, String quantity, Set<String> brands, int priority) {
        return new BasketPlanner.Need(product, new BigDecimal(quantity), brands, "reason", priority);
    }
}
