package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.model.fridge.FridgeItem;
import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;
import bg.sofia.uni.fmi.smartfridge.model.recipe.PlanStatus;
import bg.sofia.uni.fmi.smartfridge.model.recipe.PlannedUse;
import bg.sofia.uni.fmi.smartfridge.repository.FridgeItemRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PlannedUseRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReminderService;
import bg.sofia.uni.fmi.smartfridge.utils.TextUtils;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

@Service
public class ReminderServiceImpl implements ReminderService {

    private static final int EXPIRY_WARNING_DAYS = 2;

    private final FridgeItemRepository items;
    private final PlannedUseRepository plans;
    private final JournalService journal;
    private final Clock clock;
    private final HouseholdGuard guard;

    public ReminderServiceImpl(HouseholdGuard guard, FridgeItemRepository items, PlannedUseRepository plans,
                               JournalService journal, Clock clock) {
        this.guard = guard;
        this.items = items;
        this.plans = plans;
        this.journal = journal;
        this.clock = clock;
    }

    @Transactional
    @Override
    public void remind(Long householdId) {
        guard.lock(householdId);
        LocalDate today = LocalDate.now(clock);
        for (FridgeItem item : items.findExpiring(householdId, today.plusDays(EXPIRY_WARNING_DAYS))) {
            boolean expired = item.getExpiresOn().isBefore(today);
            String name = "\"" + item.getProduct().getName() + "\"";
            journal.notifyOnce(householdId, NotificationType.EXPIRY,
                expired ? name + " has expired" : name + " expires soon",
                TextUtils.quantity(item.getQuantity(), item.getProduct().getUnit()) + ", best before " +
                    TextUtils.date(item.getExpiresOn()) + ".",
                (expired ? "expired-" : "expiring-") + item.getId());
        }
        for (PlannedUse plan : plans.findByHouseholdIdAndStatusOrderByPlannedFor(householdId, PlanStatus.PLANNED)) {
            if (!plan.getPlannedFor().isAfter(today)) {
                String title = plan.getRecipe() != null ? plan.getRecipe().getName() : plan.getProduct().getName();
                journal.notifyOnce(householdId, NotificationType.PLAN, "For today: " + title,
                    "Mark it as done to remove the products from the fridge.", "plan-" + plan.getId());
            }
        }
    }
}
