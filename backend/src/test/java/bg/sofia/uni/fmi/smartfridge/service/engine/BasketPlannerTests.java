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
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class BasketPlannerTests {
    private static final Product MILK = milk();
    private static final Product BUTTER = butter();
    private static final Merchant SHOP = merchant(uuid(1), "Shop", "3", "30", "5");
    private static final Merchant MARKET = merchant(uuid(2), "Market", "2", "50", "5");

    private final BasketPlanner planner = new BasketPlanner();

    private static BasketPlanner.Need need(Product product) {
        return new BasketPlanner.Need(product, BigDecimal.ONE, Set.of(), "Needed.", 1);
    }

    @Test
    void testExplain_NamesTheCheaperOfEquallyCompleteShops() {
        List<Offer> offers = List.of(offer(uuid(1), SHOP, MILK, "A", "1", "6", 10), offer(uuid(2), MARKET, MILK, "A", "1", "9", 10));

        String text = BasketPlanner.explain(planner.quotes(List.of(need(MILK)), offers, List.of(MARKET, SHOP)), false);

        assertThat(text).startsWith("Shop has every product needed, and is the cheapest").contains("Market");
    }

    @Test
    void testExplain_PrefersCoverageAndMentionsShopsBelowTheirMinimum() {
        List<Offer> offers = List.of(offer(uuid(1), SHOP, MILK, "A", "1", "6", 10), offer(uuid(2), SHOP, BUTTER, "A", "1", "6", 10),
                offer(uuid(3), MARKET, MILK, "A", "1", "2", 10));

        String text = BasketPlanner.explain(
                planner.quotes(List.of(need(MILK), need(BUTTER)), offers, List.of(MARKET, SHOP)), false);

        assertThat(text).startsWith("Shop has every product needed and is the only shop")
                .contains("Market is skipped because its minimum order is");
    }

    @Test
    void testExplain_ReturnsNullWhenNoShopCanDeliver() {
        assertThat(BasketPlanner.explain(planner.quotes(List.of(need(MILK)), List.of(), List.of(SHOP)), false)).isNull();
    }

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
        Offer expensive = offer(uuid(1), SHOP, MILK, "A", "1", "2", 10);
        Offer cheap = offer(uuid(2), SHOP, MILK, "B", "1", "1.5", 10);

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
        Offer offer = offer(uuid(1), SHOP, MILK, "A", "1", "6", 10);

        BasketPlanner.Quote quote = planner.quotes(List.of(need(MILK, "0.2", Set.of(), 0)), List.of(offer),
                List.of(SHOP)).get(0);

        assertEquals(1, quote.picks().get(0).packs());
    }

    @Test
    void testQuotes_RespectsAcceptedBrands() {
        Offer accepted = offer(uuid(1), SHOP, MILK, "A", "1", "2", 10);
        Offer cheaper = offer(uuid(2), SHOP, MILK, "B", "1", "1", 10);

        BasketPlanner.Quote quote = planner.quotes(List.of(need(MILK, "1", Set.of("A"), 0)), List.of(accepted, cheaper),
                List.of(SHOP)).get(0);

        assertSame(accepted, quote.picks().get(0).offer());
    }

    @Test
    void testQuotes_ReportsNeedAsMissingWhenStockIsNotEnough() {
        Offer offer = offer(uuid(1), SHOP, MILK, "A", "1", "2", 2);

        BasketPlanner.Quote quote = planner.quotes(List.of(need(MILK, "3", Set.of(), 0)), List.of(offer),
                List.of(SHOP)).get(0);

        assertTrue(quote.picks().isEmpty());
        assertEquals(1, quote.missing().size());
        assertFalse(quote.canOrder());
    }

    @Test
    void testQuotes_IgnoresOffersOfOtherMerchants() {
        Offer marketOffer = offer(uuid(1), MARKET, MILK, "A", "1", "2", 10);

        BasketPlanner.Quote quote = planner.quotes(List.of(need(MILK, "3", Set.of(), 0)), List.of(marketOffer),
                List.of(SHOP)).get(0);

        assertEquals(SHOP, quote.merchant());
        assertEquals(1, quote.missing().size());
    }

    @Test
    void testQuotes_PutsQuotesThatCanBeOrderedFirst() {
        Offer shopOffer = offer(uuid(1), SHOP, MILK, "A", "1", "2", 10);
        Offer marketOffer = offer(uuid(2), MARKET, MILK, "A", "1", "1.5", 10);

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
                offer(uuid(1), SHOP, MILK, "A", "1", "5", 10),
                offer(uuid(2), SHOP, BUTTER, "A", "1", "5", 10),
                offer(uuid(3), MARKET, MILK, "A", "1", "6", 10));

        List<BasketPlanner.Quote> quotes = planner.quotes(
                List.of(need(MILK, "1", Set.of(), 0), need(BUTTER, "1", Set.of(), 0)), offers, List.of(MARKET, SHOP));

        assertEquals(SHOP, quotes.get(0).merchant());
        assertEquals(MARKET, quotes.get(1).merchant());
    }

    @Test
    void testBest_EmptyWhenNoMerchantCanFulfil() {
        Offer offer = offer(uuid(1), SHOP, MILK, "A", "1", "1", 10);

        assertTrue(planner.best(List.of(need(MILK, "1", Set.of(), 0)), List.of(offer), List.of(SHOP)).isEmpty());
    }

    @Test
    void testBest_ReturnsQuoteThatCanBeOrdered() {
        Offer offer = offer(uuid(1), SHOP, MILK, "A", "1", "5", 10);

        Optional<BasketPlanner.Quote> best = planner.best(List.of(need(MILK, "1", Set.of(), 0)), List.of(offer),
                List.of(SHOP));

        assertTrue(best.isPresent());
        assertEquals(SHOP, best.get().merchant());
    }

    @Test
    void testBestWithin_DropsLeastImportantNeedsFirst() {
        Merchant noMinimum = merchant(uuid(3), "Corner", "0", "0", "0");
        List<Offer> offers = List.of(
                offer(uuid(1), noMinimum, MILK, "A", "1", "2", 10),
                offer(uuid(2), noMinimum, BUTTER, "A", "1", "5", 10));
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
        Merchant noMinimum = merchant(uuid(3), "Corner", "0", "0", "0");
        Offer offer = offer(uuid(1), noMinimum, MILK, "A", "1", "2", 10);

        assertTrue(planner.bestWithin(List.of(need(MILK, "1", Set.of(), 0)), List.of(offer), List.of(noMinimum),
                BigDecimal.ONE).isEmpty());
    }

    private static BasketPlanner.Need need(Product product, String quantity, Set<String> brands, int priority) {
        return new BasketPlanner.Need(product, new BigDecimal(quantity), brands, "reason", priority);
    }
}
