package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.output.shopping.LowStockItemDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.shopping.MerchantQuoteDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.shopping.ShoppingItemDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.shopping.ShoppingListDTO;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.ShoppingItemAlreadyOrderedException;
import bg.sofia.uni.fmi.smartfridge.exception.shopping.ShoppingItemNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingItem;
import bg.sofia.uni.fmi.smartfridge.model.shopping.ShoppingStatus;
import bg.sofia.uni.fmi.smartfridge.repository.ProductRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ShoppingItemRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReplenishmentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ShoppingService;
import bg.sofia.uni.fmi.smartfridge.service.contract.StockService;
import bg.sofia.uni.fmi.smartfridge.service.engine.BasketPlanner;
import bg.sofia.uni.fmi.smartfridge.service.engine.StockLevel;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

@Service
public class ShoppingServiceImpl implements ShoppingService {

    private final HouseholdGuard guard;
    private final ShoppingItemRepository items;
    private final ProductRepository products;
    private final StockService stock;
    private final ReplenishmentService replenishment;
    private final JournalService journal;
    private final Clock clock;

    public ShoppingServiceImpl(HouseholdGuard guard, ShoppingItemRepository items, ProductRepository products,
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
    @Override
    public ShoppingListDTO get(AuthUser user) {
        UUID householdId = user.householdId();
        List<LowStockItemDTO> low = stock.levels(householdId).stream().filter(StockLevel::isLow)
                .map(level -> new LowStockItemDTO(level.product().getId(), level.product().getName(),
                        level.product().getUnit(), level.refillQuantity(), level.onOrder(),
                        level.isSnoozed(clock.instant()) ? level.rule().getSnoozedUntil() : null)).toList();
        List<ShoppingItemDTO> listed = items.findByStatuses(householdId, EnumSet.allOf(ShoppingStatus.class)).stream()
                .map(ShoppingItemDTO::from).toList();
        List<BasketPlanner.Quote> quotes = replenishment.compare(user);
        return new ShoppingListDTO(low, listed, quotes.stream().map(MerchantQuoteDTO::from).toList(),
                BasketPlanner.explain(quotes, false));
    }

    @Transactional
    @Override
    public void add(AuthUser user, UUID productId, BigDecimal quantity, String note) {
        guard.lock(user.householdId());
        Product product = products.findVisibleById(user.householdId(), productId)
                .orElseThrow(() -> new ProductNotFoundException(ExceptionMessages.Product.productNotFound()));
        put(user, product, quantity, note);
    }

    @Transactional
    @Override
    public void put(AuthUser user, Product product, BigDecimal quantity, String note) {
        boolean owner = user.role() == Role.OWNER;
        ShoppingItem item = new ShoppingItem();
        item.setHouseholdId(user.householdId());
        item.setProduct(product);
        item.setQuantity(quantity);
        item.setStatus(owner ? ShoppingStatus.ACCEPTED : ShoppingStatus.PROPOSED);
        item.setSuggested(!owner);
        item.setAddedBy(user.name());
        item.setNote(note == null || note.isBlank() ? null : note.trim());
        item.setCreatedAt(clock.instant());
        items.save(item);
        if (!owner) {
            journal.notify(user.householdId(), NotificationType.STOCK, user.name() + " suggests \"" + product.getName() + "\"",
                    TextUtils.quantity(quantity, product.getUnit()) + ". Accept the suggestion in the shopping list.", null);
        }
    }

    @Transactional
    @Override
    public void accept(AuthUser user, UUID itemId) {
        user.requireOwner();
        guard.lock(user.householdId());
        ShoppingItem item = find(user, itemId);
        if (item.getStatus() == ShoppingStatus.PROPOSED) {
            item.setStatus(ShoppingStatus.ACCEPTED);
            item.setSuggested(false);
        }
    }

    @Transactional
    @Override
    public void remove(AuthUser user, UUID itemId) {
        guard.lock(user.householdId());
        ShoppingItem item = find(user, itemId);
        if (item.getStatus() == ShoppingStatus.ORDERED) {
            throw new ShoppingItemAlreadyOrderedException(ExceptionMessages.Shopping.alreadyOrdered(item.getOrderId()));
        }
        if (user.role() != Role.OWNER && item.getStatus() != ShoppingStatus.PROPOSED) {
            user.requireOwner();
        }
        items.delete(item);
    }

    private ShoppingItem find(AuthUser user, UUID itemId) {
        return items.findByIdAndHouseholdId(itemId, user.householdId())
                .orElseThrow(() -> new ShoppingItemNotFoundException(ExceptionMessages.Shopping.shoppingItemNotFound()));
    }
}
