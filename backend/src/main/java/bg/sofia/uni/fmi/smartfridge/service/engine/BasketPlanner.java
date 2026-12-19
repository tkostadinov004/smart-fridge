package bg.sofia.uni.fmi.smartfridge.service.engine;

import bg.sofia.uni.fmi.smartfridge.model.merchant.Merchant;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Offer;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Component
public class BasketPlanner {

    public record Need(Product product, BigDecimal quantity, Set<String> brands, String reason, int priority) {
    }

    public record Pick(Need need, Offer offer, int packs) {
        public BigDecimal cost() {
            return offer.getPrice().multiply(BigDecimal.valueOf(packs));
        }
    }

    public record Quote(Merchant merchant, List<Pick> picks, List<Need> missing, BigDecimal subtotal, BigDecimal fee) {
        public BigDecimal total() {
            return subtotal.add(fee);
        }

        public boolean belowMinimum() {
            return subtotal.compareTo(merchant.getMinOrder()) < 0;
        }

        public boolean canOrder() {
            return !picks.isEmpty() && !belowMinimum();
        }
    }

    public List<Quote> quotes(Collection<Need> needs, Collection<Offer> offers, Collection<Merchant> merchants) {
        return merchants.stream().map(merchant -> quote(needs, offers, merchant))
                .sorted(Comparator.comparing(Quote::canOrder).reversed()
                        .thenComparing(quote -> quote.missing().size())
                        .thenComparing(Quote::total))
                .toList();
    }

    public Optional<Quote> best(Collection<Need> needs, Collection<Offer> offers, Collection<Merchant> merchants) {
        return quotes(needs, offers, merchants).stream().filter(Quote::canOrder).findFirst();
    }

    public Optional<Quote> bestWithin(Collection<Need> needs, Collection<Offer> offers, Collection<Merchant> merchants,
                                      BigDecimal maxTotal) {
        return merchants.stream().map(merchant -> trimTo(quote(needs, offers, merchant), maxTotal))
                .filter(Quote::canOrder)
                .min(Comparator.comparing((Quote quote) -> quote.missing().size()).thenComparing(Quote::total));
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
