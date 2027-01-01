package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.exception.fridge.BatchNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.fridge.InsufficientFridgeStockException;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.fridge.EventType;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeEvent;
import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.repository.FridgeEventRepository;
import bg.sofia.uni.fmi.smartfridge.repository.FridgeItemRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ProductRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeService;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

@Service
@Transactional
public class FridgeServiceImpl implements FridgeService {

    private final HouseholdGuard guard;
    private final ProductRepository products;
    private final FridgeItemRepository items;
    private final FridgeEventRepository events;
    private final Clock clock;

    public FridgeServiceImpl(HouseholdGuard guard, ProductRepository products, FridgeItemRepository items,
                             FridgeEventRepository events, Clock clock) {
        this.guard = guard;
        this.products = products;
        this.items = items;
        this.events = events;
        this.clock = clock;
    }

    @Override
    public void add(AuthUser user, UUID productId, BigDecimal quantity, String brand, LocalDate expiresOn) {
        guard.lock(user.householdId());
        Product product = products.findVisibleById(user.householdId(), productId)
                .orElseThrow(() -> new ProductNotFoundException(ExceptionMessages.Product.productNotFound()));
        store(user.householdId(), product, quantity, brand, expiresOn, EventType.ADDED, user.name(), null);
    }

    @Override
    public void consume(AuthUser user, UUID productId, BigDecimal quantity, boolean thrownAway, String note) {
        guard.lock(user.householdId());
        take(user, productId, quantity, thrownAway ? EventType.REMOVED : EventType.CONSUMED, note);
    }

    @Override
    public void correct(AuthUser user, UUID itemId, BigDecimal quantity, LocalDate expiresOn) {
        guard.lock(user.householdId());
        FridgeItem item = items.findByIdAndHouseholdId(itemId, user.householdId())
                .orElseThrow(() -> new BatchNotFoundException(ExceptionMessages.Fridge.batchNotFound()));
        record(user.householdId(), item.getProduct(), EventType.CORRECTED, quantity, user.name(),
                "Before correction: " + TextUtils.quantity(item.getQuantity(), item.getProduct().getUnit()));
        if (quantity.signum() == 0) {
            items.delete(item);
        } else {
            item.setQuantity(quantity);
            item.setExpiresOn(expiresOn);
        }
    }

    @Override
    public void take(AuthUser user, UUID productId, BigDecimal quantity, EventType type, String note) {
        List<FridgeItem> batches = items.findByProduct(user.householdId(), productId).stream()
                .sorted(Comparator.comparing(FridgeItem::getExpiresOn, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        BigDecimal available = batches.stream().map(FridgeItem::getQuantity).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (batches.isEmpty()) {
            throw new InsufficientFridgeStockException(ExceptionMessages.Fridge.notInFridge());
        }
        Product product = batches.get(0).getProduct();
        if (available.compareTo(quantity) < 0) {
            throw new InsufficientFridgeStockException(ExceptionMessages.Fridge.notEnough(
                    TextUtils.quantity(available, product.getUnit()), product.getName()));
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

    @Override
    public void store(UUID householdId, Product product, BigDecimal quantity, String brand, LocalDate expiresOn,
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

    private void record(UUID householdId, Product product, EventType type, BigDecimal quantity, String actor, String note) {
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
