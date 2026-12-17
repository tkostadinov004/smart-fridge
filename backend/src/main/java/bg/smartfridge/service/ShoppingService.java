package bg.smartfridge.service;

import bg.smartfridge.domain.NotificationType;
import bg.smartfridge.domain.Product;
import bg.smartfridge.domain.Role;
import bg.smartfridge.domain.ShoppingItem;
import bg.smartfridge.domain.ShoppingStatus;
import bg.smartfridge.repo.ProductRepository;
import bg.smartfridge.repo.ShoppingItemRepository;
import bg.smartfridge.security.AuthUser;
import bg.smartfridge.web.Views;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;

/** Списъкът за пазаруване: свършващите продукти и добавеното на ръка. */
@Service
public class ShoppingService {

    private final HouseholdGuard guard;
    private final ShoppingItemRepository items;
    private final ProductRepository products;
    private final StockService stock;
    private final ReplenishmentService replenishment;
    private final JournalService journal;
    private final Clock clock;

    public ShoppingService(HouseholdGuard guard, ShoppingItemRepository items, ProductRepository products,
                           StockService stock, ReplenishmentService replenishment, JournalService journal, Clock clock) {
        this.guard = guard;
        this.items = items;
        this.products = products;
        this.stock = stock;
        this.replenishment = replenishment;
        this.journal = journal;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Views.ShoppingList get(Long householdId) {
        List<Views.LowItem> low = stock.levels(householdId).stream().filter(StockLevel::isLow)
                .map(level -> new Views.LowItem(level.product().getId(), level.product().getName(),
                        level.product().getUnit(), level.refillQuantity(), level.onOrder(),
                        level.isSnoozed(clock.instant()) ? level.rule().getSnoozedUntil() : null)).toList();
        List<Views.ShoppingView> listed = items.findByStatuses(householdId, EnumSet.allOf(ShoppingStatus.class)).stream()
                .map(item -> new Views.ShoppingView(item.getId(), item.getProduct().getId(), item.getProduct().getName(),
                        item.getProduct().getUnit(), item.getQuantity(), item.getStatus(), item.getAddedBy(),
                        item.getNote(), item.getOrderId())).toList();
        List<Views.QuoteView> quotes = replenishment.compare(householdId).stream()
                .map(quote -> new Views.QuoteView(quote.merchant().getId(), quote.merchant().getName(), quote.picks().size(),
                        quote.missing().stream().map(need -> need.product().getName()).toList(), quote.subtotal(),
                        quote.fee(), quote.total(), quote.merchant().getDeliveryHours(), quote.merchant().getMinOrder(),
                        quote.belowMinimum())).toList();
        return new Views.ShoppingList(low, listed, quotes);
    }

    @Transactional
    public void add(AuthUser user, Long productId, BigDecimal quantity, String note) {
        guard.lock(user.householdId());
        Product product = products.findVisibleById(user.householdId(), productId)
                .orElseThrow(() -> BusinessException.notFound("Продуктът"));
        put(user, product, quantity, note);
    }

    /** Добавеното от собственика влиза направо, а от член чака собственика. */
    @Transactional
    public void put(AuthUser user, Product product, BigDecimal quantity, String note) {
        boolean owner = user.role() == Role.OWNER;
        ShoppingItem item = new ShoppingItem();
        item.setHouseholdId(user.householdId());
        item.setProduct(product);
        item.setQuantity(quantity);
        item.setStatus(owner ? ShoppingStatus.ACCEPTED : ShoppingStatus.PROPOSED);
        item.setAddedBy(user.name());
        item.setNote(note == null || note.isBlank() ? null : note.trim());
        item.setCreatedAt(clock.instant());
        items.save(item);
        if (!owner) {
            journal.notify(user.householdId(), NotificationType.STOCK, user.name() + " предлага „" + product.getName() + "“",
                    Texts.quantity(quantity, product.getUnit()) + ". Приемете предложението в списъка за пазаруване.", null);
        }
    }

    @Transactional
    public void accept(AuthUser user, Long itemId) {
        user.requireOwner();
        guard.lock(user.householdId());
        ShoppingItem item = find(user, itemId);
        if (item.getStatus() == ShoppingStatus.PROPOSED) {
            item.setStatus(ShoppingStatus.ACCEPTED);
        }
    }

    @Transactional
    public void remove(AuthUser user, Long itemId) {
        guard.lock(user.householdId());
        ShoppingItem item = find(user, itemId);
        if (item.getStatus() == ShoppingStatus.ORDERED) {
            throw BusinessException.conflict("Продуктът вече е в поръчка №" + item.getOrderId() + ". Махнете го оттам.");
        }
        if (user.role() != Role.OWNER && item.getStatus() != ShoppingStatus.PROPOSED) {
            user.requireOwner();
        }
        items.delete(item);
    }

    private ShoppingItem find(AuthUser user, Long itemId) {
        return items.findByIdAndHouseholdId(itemId, user.householdId())
                .orElseThrow(() -> BusinessException.notFound("Продуктът в списъка"));
    }
}
