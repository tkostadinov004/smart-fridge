package bg.sofia.uni.fmi.smartfridge.service.engine;

import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Offer;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Plans which merchant should fulfil a set of needs and at what cost.
 *
 * <p>For every merchant the cheapest offer with enough stock is picked for each need. Needs that a merchant
 * cannot fulfil are reported as missing.</p>
 */
@Component
public class BasketPlanner {

    private static final Comparator<Quote> BEST_FIRST = Comparator.comparing(Quote::canOrder).reversed()
            .thenComparing(quote -> quote.missing().size())
            .thenComparing(Quote::total);

    /**
     * Something the household needs to buy.
     *
     * @param product  the product
     * @param quantity the quantity in the unit of the product
     * @param brands   the accepted brands, or an empty set to accept any brand
     * @param reason   why the product is needed
     * @param priority the priority of the need. Needs with a higher value are dropped first when trimming to a budget.
     */
    public record Need(Product product, BigDecimal quantity, Set<String> brands, String reason, int priority) {
    }

    /**
     * The offer chosen for a need.
     *
     * @param need  the need
     * @param offer the chosen offer
     * @param packs the number of packs that cover the needed quantity
     */
    public record Pick(Need need, Offer offer, int packs) {
        /**
         * Returns the price of all packs.
         *
         * @return the price of one pack multiplied by the number of packs
         */
        public BigDecimal cost() {
            return offer.getPrice().multiply(BigDecimal.valueOf(packs));
        }
    }

    /**
     * What a merchant would charge for a set of needs.
     *
     * @param merchant the merchant
     * @param picks    the needs the merchant can fulfil
     * @param missing  the needs the merchant cannot fulfil
     * @param subtotal the price of all picks
     * @param fee      the delivery fee
     */
    public record Quote(Merchant merchant, List<Pick> picks, List<Need> missing, BigDecimal subtotal, BigDecimal fee) {
        /**
         * Returns the subtotal together with the delivery fee.
         *
         * @return the total
         */
        public BigDecimal total() {
            return subtotal.add(fee);
        }

        /**
         * Checks whether the subtotal is below the minimum order of the merchant.
         *
         * @return {@code true} if the subtotal is below the minimum, {@code false} otherwise
         */
        public boolean belowMinimum() {
            return subtotal.compareTo(merchant.getMinOrder()) < 0;
        }

        /**
         * Checks whether the quote can be turned into an order.
         *
         * @return {@code true} if at least one need is picked and the minimum order is reached, {@code false} otherwise
         */
        public boolean canOrder() {
            return !picks.isEmpty() && !belowMinimum();
        }
    }

    /**
     * Returns a quote from every merchant.
     *
     * <p>Quotes that can be ordered come first, then the ones with fewer missing needs, then the cheaper ones.</p>
     *
     * @param needs     the needs to fulfil
     * @param offers    the offers of all merchants for the needed products
     * @param merchants the merchants to ask
     * @return a list of {@link Quote}, best first
     */
    public List<Quote> quotes(Collection<Need> needs, Collection<Offer> offers, Collection<Merchant> merchants) {
        return merchants.stream().map(merchant -> quote(needs, offers, merchant))
                .sorted(BEST_FIRST).toList();
    }

    /**
     * Returns the best quote that can be ordered.
     *
     * @param needs     the needs to fulfil
     * @param offers    the offers of all merchants for the needed products
     * @param merchants the merchants to ask
     * @return the best {@link Quote}, or an empty {@link Optional} if no merchant can fulfil an order
     */
    public Optional<Quote> best(Collection<Need> needs, Collection<Offer> offers, Collection<Merchant> merchants) {
        return quotes(needs, offers, merchants).stream().filter(Quote::canOrder).findFirst();
    }

    /**
     * Returns a quote from every merchant, trimmed so that its total does not exceed a budget.
     *
     * <p>The picks with the highest priority value, and then the most expensive ones, are dropped until the total
     * fits the budget. The order of the quotes is the same as in {@link #quotes}.</p>
     *
     * @param needs     the needs to fulfil
     * @param offers    the offers of all merchants for the needed products
     * @param merchants the merchants to ask
     * @param maxTotal  the most the order may cost
     * @return a list of {@link Quote}, best first
     */
    public List<Quote> quotesWithin(Collection<Need> needs, Collection<Offer> offers, Collection<Merchant> merchants,
                                    BigDecimal maxTotal) {
        return merchants.stream().map(merchant -> trimTo(quote(needs, offers, merchant), maxTotal))
                .sorted(BEST_FIRST).toList();
    }

    /**
     * Returns the best quote whose total does not exceed a budget.
     *
     * @param needs     the needs to fulfil
     * @param offers    the offers of all merchants for the needed products
     * @param merchants the merchants to ask
     * @param maxTotal  the most the order may cost
     * @return the best {@link Quote}, or an empty {@link Optional} if nothing can be ordered within the budget
     */
    public Optional<Quote> bestWithin(Collection<Need> needs, Collection<Offer> offers, Collection<Merchant> merchants,
                                      BigDecimal maxTotal) {
        return quotesWithin(needs, offers, merchants, maxTotal).stream().filter(Quote::canOrder).findFirst();
    }

    /**
     * Explains why the first quote is the best one.
     *
     * @param ranked       the quotes, best first
     * @param withinBudget whether the quotes were trimmed to a budget
     * @return the explanation, or {@code null} if no quote can be ordered
     */
    public static String explain(List<Quote> ranked, boolean withinBudget) {
        if (ranked.isEmpty() || !ranked.get(0).canOrder()) {
            return null;
        }
        Quote best = ranked.get(0);
        String name = best.merchant().getName();
        List<Quote> rivals = ranked.stream().skip(1).filter(Quote::canOrder).toList();
        List<Quote> equal = rivals.stream().filter(quote -> quote.missing().size() == best.missing().size()).toList();

        int all = best.picks().size() + best.missing().size();
        StringBuilder text = new StringBuilder(name)
                .append(best.missing().isEmpty() ? " has every product needed"
                        : " covers " + best.picks().size() + " of the " + all + " products needed")
                .append(withinBudget ? " within the budget" : "");
        if (rivals.isEmpty()) {
            text.append(" and is the only shop that can take this order.");
        } else if (equal.isEmpty()) {
            text.append(", more than any other shop that can take this order.");
        } else {
            Quote next = equal.get(0);
            text.append(next.total().compareTo(best.total()) == 0 ? ", and no equally good shop is cheaper: "
                            : ", and is the cheapest of the shops that do: ")
                    .append(TextUtils.money(best.total())).append(" with delivery, against ")
                    .append(TextUtils.money(next.total())).append(" at ").append(next.merchant().getName()).append('.');
        }
        ranked.stream().filter(quote -> !quote.picks().isEmpty() && quote.belowMinimum()).forEach(quote ->
                text.append(' ').append(quote.merchant().getName()).append(" is skipped because its minimum order is ")
                        .append(TextUtils.money(quote.merchant().getMinOrder())).append('.'));
        return text.toString();
    }

    private static Quote trimTo(Quote quote, BigDecimal maxTotal) {
        List<Pick> kept = new ArrayList<>(quote.picks());
        kept.sort(Comparator.comparingInt((Pick pick) -> pick.need().priority()).thenComparing(Pick::cost));
        List<Need> missing = new ArrayList<>(quote.missing());
        Quote current = quote;
        while (!kept.isEmpty() && current.total().compareTo(maxTotal) > 0) {
            missing.add(kept.remove(kept.size() - 1).need());
            current = build(quote.merchant(), List.copyOf(kept), List.copyOf(missing));
        }
        return current;
    }

    /**
     * Returns the delivery fee of a merchant for a subtotal.
     *
     * @param merchant the merchant
     * @param subtotal the price of the products
     * @return {@link BigDecimal#ZERO} if the subtotal reaches the free delivery threshold, otherwise the delivery fee
     */
    public static BigDecimal deliveryFee(Merchant merchant, BigDecimal subtotal) {
        return subtotal.compareTo(merchant.getFreeDeliveryFrom()) >= 0 ? BigDecimal.ZERO : merchant.getDeliveryFee();
    }

    private Quote quote(Collection<Need> needs, Collection<Offer> offers, Merchant merchant) {
        List<Pick> picks = new ArrayList<>();
        List<Need> missing = new ArrayList<>();
        for (Need need : needs) {
            offers.stream()
                    .filter(offer -> offer.getMerchant().getId().equals(merchant.getId()))
                    .filter(offer -> offer.getProduct().getId().equals(need.product().getId()))
                    .filter(offer -> need.brands().isEmpty() || need.brands().contains(offer.getBrand()))
                    .map(offer -> new Pick(need, offer, packsFor(need.quantity(), offer.getPackSize())))
                    .filter(pick -> pick.offer().getStock() >= pick.packs())
                    .min(Comparator.comparing(Pick::cost).thenComparing(pick -> pick.offer().getId()))
                    .ifPresentOrElse(picks::add, () -> missing.add(need));
        }
        return build(merchant, picks, missing);
    }

    private static Quote build(Merchant merchant, List<Pick> picks, List<Need> missing) {
        BigDecimal subtotal = picks.stream().map(Pick::cost).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Quote(merchant, picks, missing, subtotal, deliveryFee(merchant, subtotal));
    }

    private static int packsFor(BigDecimal quantity, BigDecimal packSize) {
        return Math.max(1, quantity.divide(packSize, 0, RoundingMode.CEILING).intValue());
    }
}
