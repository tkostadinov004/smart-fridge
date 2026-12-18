package bg.smartfridge.service;

import bg.smartfridge.domain.EventType;
import bg.smartfridge.domain.FridgeEvent;
import bg.smartfridge.domain.FridgeItem;
import bg.smartfridge.domain.Product;
import bg.smartfridge.repo.FridgeEventRepository;
import bg.smartfridge.repo.FridgeItemRepository;
import bg.smartfridge.repo.ProductRepository;
import bg.smartfridge.security.AuthUser;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

@Service
@Transactional
public class FridgeService {

    private final HouseholdGuard guard;
    private final ProductRepository products;
    private final FridgeItemRepository items;
    private final FridgeEventRepository events;
    private final Clock clock;

    public FridgeService(HouseholdGuard guard, ProductRepository products, FridgeItemRepository items,
                         FridgeEventRepository events, Clock clock) {
        this.guard = guard;
        this.products = products;
        this.items = items;
        this.events = events;
        this.clock = clock;
    }

    public void add(AuthUser user, Long productId, BigDecimal quantity, String brand, LocalDate expiresOn) {
        guard.lock(user.householdId());
        Product product = products.findVisibleById(user.householdId(), productId)
                .orElseThrow(() -> BusinessException.notFound("Product"));
        store(user.householdId(), product, quantity, brand, expiresOn, EventType.ADDED, user.name(), null);
    }

    public void consume(AuthUser user, Long productId, BigDecimal quantity, boolean thrownAway, String note) {
        guard.lock(user.householdId());
        take(user, productId, quantity, thrownAway ? EventType.REMOVED : EventType.CONSUMED, note);
    }

    public void correct(AuthUser user, Long itemId, BigDecimal quantity, LocalDate expiresOn) {
        guard.lock(user.householdId());
        FridgeItem item = items.findByIdAndHouseholdId(itemId, user.householdId())
                .orElseThrow(() -> BusinessException.notFound("Batch"));
        record(user.householdId(), item.getProduct(), EventType.CORRECTED, quantity, user.name(),
                "Before correction: " + Texts.quantity(item.getQuantity(), item.getProduct().getUnit()));
        if (quantity.signum() == 0) {
            items.delete(item);
        } else {
            item.setQuantity(quantity);
            item.setExpiresOn(expiresOn);
        }
    }

    public void take(AuthUser user, Long productId, BigDecimal quantity, EventType type, String note) {
        List<FridgeItem> batches = items.findByProduct(user.householdId(), productId).stream()
                .sorted(Comparator.comparing(FridgeItem::getExpiresOn, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        BigDecimal available = batches.stream().map(FridgeItem::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (batches.isEmpty()) {
            throw BusinessException.conflict("This product is no longer in the fridge.");
        }
        Product product = batches.get(0).getProduct();
        if (available.compareTo(quantity) < 0) {
            throw BusinessException.conflict("The fridge only has " + Texts.quantity(available, product.getUnit())
                    + " of \"" + product.getName() + "\".");
        }
        BigDecimal left = quantity;
        for (FridgeItem batch : batches) {
            if (left.signum() == 0) {
                break;
            }
            BigDecimal taken = left.min(batch.getQuantity());
            left = left.subtract(taken);
            if (taken.compareTo(batch.getQuantity()) == 0) {
                items.delete(batch);
            } else {
                batch.setQuantity(batch.getQuantity().subtract(taken));
            }
        }
        record(user.householdId(), product, type, quantity, user.name(), note);
    }

    public void store(Long householdId, Product product, BigDecimal quantity, String brand, LocalDate expiresOn,
                      EventType type, String actor, String note) {
        FridgeItem item = new FridgeItem();
        item.setHouseholdId(householdId);
        item.setProduct(product);
        item.setBrand(brand == null || brand.isBlank() ? null : brand.trim());
        item.setQuantity(quantity);
        item.setAddedAt(clock.instant());
        item.setExpiresOn(expiresOn != null ? expiresOn : LocalDate.now(clock).plusDays(product.getShelfLifeDays()));
        items.save(item);
        record(householdId, product, type, quantity, actor, note);
    }

    private void record(Long householdId, Product product, EventType type, BigDecimal quantity, String actor, String note) {
        FridgeEvent event = new FridgeEvent();
        event.setHouseholdId(householdId);
        event.setProduct(product);
        event.setType(type);
        event.setQuantity(quantity);
        event.setActor(actor);
        event.setNote(note);
        event.setOccurredAt(clock.instant());
        events.save(event);
    }
}
