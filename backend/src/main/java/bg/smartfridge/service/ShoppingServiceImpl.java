package bg.smartfridge.service;

import bg.smartfridge.dto.output.shopping.LowStockItemDTO;
import bg.smartfridge.dto.output.shopping.MerchantQuoteDTO;
import bg.smartfridge.dto.output.shopping.ShoppingItemDTO;
import bg.smartfridge.dto.output.shopping.ShoppingListDTO;
import bg.smartfridge.exception.product.ProductNotFoundException;
import bg.smartfridge.exception.shopping.ShoppingItemAlreadyOrderedException;
import bg.smartfridge.exception.shopping.ShoppingItemNotFoundException;
import bg.smartfridge.model.auth.AuthUser;
import bg.smartfridge.model.auth.Role;
import bg.smartfridge.model.journal.NotificationType;
import bg.smartfridge.model.product.Product;
import bg.smartfridge.model.shopping.ShoppingItem;
import bg.smartfridge.model.shopping.ShoppingStatus;
import bg.smartfridge.repository.ProductRepository;
import bg.smartfridge.repository.ShoppingItemRepository;
import bg.smartfridge.service.common.HouseholdGuard;
import bg.smartfridge.service.contract.JournalService;
import bg.smartfridge.service.contract.ReplenishmentService;
import bg.smartfridge.service.contract.ShoppingService;
import bg.smartfridge.service.contract.StockService;
import bg.smartfridge.service.engine.StockLevel;
import bg.smartfridge.utils.TextUtils;
import bg.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.EnumSet;
import java.util.List;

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
    public ShoppingListDTO get(Long householdId) {
        List<LowStockItemDTO> low = stock.levels(householdId).stream().filter(StockLevel::isLow)
                .map(level -> new LowStockItemDTO(level.product().getId(), level.product().getName(),
                        level.product().getUnit(), level.refillQuantity(), level.onOrder(),
                        level.isSnoozed(clock.instant()) ? level.rule().getSnoozedUntil() : null)).toList();
        List<ShoppingItemDTO> listed = items.findByStatuses(householdId, EnumSet.allOf(ShoppingStatus.class)).stream()
                .map(ShoppingItemDTO::from).toList();
        List<MerchantQuoteDTO> quotes = replenishment.compare(householdId).stream()
                .map(MerchantQuoteDTO::from).toList();
        return new ShoppingListDTO(low, listed, quotes);
    }

    @Transactional
    @Override
    public void add(AuthUser user, Long productId, BigDecimal quantity, String note) {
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
    public void accept(AuthUser user, Long itemId) {
        user.requireOwner();
        guard.lock(user.householdId());
        ShoppingItem item = find(user, itemId);
        if (item.getStatus() == ShoppingStatus.PROPOSED) {
            item.setStatus(ShoppingStatus.ACCEPTED);
        }
    }

    @Transactional
    @Override
    public void remove(AuthUser user, Long itemId) {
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

    private ShoppingItem find(AuthUser user, Long itemId) {
        return items.findByIdAndHouseholdId(itemId, user.householdId())
                .orElseThrow(() -> new ShoppingItemNotFoundException(ExceptionMessages.Shopping.shoppingItemNotFound()));
    }
}
