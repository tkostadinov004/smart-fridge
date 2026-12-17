package bg.smartfridge.service;

import bg.smartfridge.domain.FridgeItem;
import bg.smartfridge.domain.NotificationType;
import bg.smartfridge.domain.PlanStatus;
import bg.smartfridge.domain.PlannedUse;
import bg.smartfridge.repo.FridgeItemRepository;
import bg.smartfridge.repo.PlannedUseRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/** Напомняния за изтичащи продукти и планирани ястия. Всяко се праща по веднъж. */
@Service
public class ReminderService {

    private static final int EXPIRY_WARNING_DAYS = 2;

    private final FridgeItemRepository items;
    private final PlannedUseRepository plans;
    private final JournalService journal;
    private final Clock clock;

    public ReminderService(FridgeItemRepository items, PlannedUseRepository plans, JournalService journal, Clock clock) {
        this.items = items;
        this.plans = plans;
        this.journal = journal;
        this.clock = clock;
    }

    @Transactional
    public void remind(Long householdId) {
        LocalDate today = LocalDate.now(clock);
        for (FridgeItem item : items.findExpiring(householdId, today.plusDays(EXPIRY_WARNING_DAYS))) {
            boolean expired = item.getExpiresOn().isBefore(today);
            String name = "„" + item.getProduct().getName() + "“";
            journal.notifyOnce(householdId, NotificationType.EXPIRY,
                    expired ? name + " е с изтекъл срок" : name + " изтича скоро",
                    Texts.quantity(item.getQuantity(), item.getProduct().getUnit()) + ", срок на годност " + Texts.date(item.getExpiresOn()) + ".",
                    (expired ? "expired-" : "expiring-") + item.getId());
        }
        for (PlannedUse plan : plans.findByHouseholdIdAndStatusOrderByPlannedFor(householdId, PlanStatus.PLANNED)) {
            if (!plan.getPlannedFor().isAfter(today)) {
                String title = plan.getRecipe() != null ? plan.getRecipe().getName() : plan.getProduct().getName();
                journal.notifyOnce(householdId, NotificationType.PLAN, "За днес: " + title,
                        "Отбележете го като готово, за да се извадят продуктите от хладилника.", "plan-" + plan.getId());
            }
        }
    }
}
