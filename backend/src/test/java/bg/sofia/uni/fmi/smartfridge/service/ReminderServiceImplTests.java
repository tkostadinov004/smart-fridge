package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.model.journal.NotificationType;
import bg.sofia.uni.fmi.smartfridge.model.recipe.PlanStatus;
import bg.sofia.uni.fmi.smartfridge.model.recipe.PlannedUse;
import bg.sofia.uni.fmi.smartfridge.model.recipe.Recipe;
import bg.sofia.uni.fmi.smartfridge.repository.FridgeItemRepository;
import bg.sofia.uni.fmi.smartfridge.repository.PlannedUseRepository;
import bg.sofia.uni.fmi.smartfridge.service.contract.JournalService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static bg.sofia.uni.fmi.smartfridge.TestData.CLOCK;
import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.TODAY;
import static bg.sofia.uni.fmi.smartfridge.TestData.fridgeItem;
import static bg.sofia.uni.fmi.smartfridge.TestData.milk;
import static bg.sofia.uni.fmi.smartfridge.TestData.uuid;
import static bg.sofia.uni.fmi.smartfridge.TestData.withId;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ReminderServiceImplTests {
    @Mock
    private FridgeItemRepository items;
    @Mock
    private PlannedUseRepository plans;
    @Mock
    private JournalService journal;

    private ReminderServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new ReminderServiceImpl(items, plans, journal, CLOCK);
    }

    @Test
    void testRemind_DoesNothingWithoutExpiringProductsOrPlans() {
        when(items.findExpiring(HOUSEHOLD_ID, TODAY.plusDays(2))).thenReturn(List.of());
        when(plans.findByHouseholdIdAndStatusOrderByPlannedFor(HOUSEHOLD_ID, PlanStatus.PLANNED)).thenReturn(List.of());

        service.remind(HOUSEHOLD_ID);

        verifyNoInteractions(journal);
    }

    @Test
    void testRemind_WarnsAboutExpiredAndExpiringProducts() {
        when(items.findExpiring(HOUSEHOLD_ID, TODAY.plusDays(2))).thenReturn(List.of(
                fridgeItem(uuid(5), milk(), "1", LocalDate.of(2026, 3, 14)),
                fridgeItem(uuid(6), milk(), "0.5", LocalDate.of(2026, 3, 16))));
        when(plans.findByHouseholdIdAndStatusOrderByPlannedFor(HOUSEHOLD_ID, PlanStatus.PLANNED)).thenReturn(List.of());

        service.remind(HOUSEHOLD_ID);

        verify(journal, times(1)).notifyOnce(HOUSEHOLD_ID, NotificationType.EXPIRY, "\"Milk\" has expired",
                "1 l, best before 14.03.2026.", "expired-" + uuid(5));
        verify(journal, times(1)).notifyOnce(HOUSEHOLD_ID, NotificationType.EXPIRY, "\"Milk\" expires soon",
                "0,5 l, best before 16.03.2026.", "expiring-" + uuid(6));
    }

    @Test
    void testRemind_RemindsAboutPlansForTodayAndEarlier() {
        Recipe recipe = new Recipe();
        recipe.setName("Pancakes");
        PlannedUse today = plan(uuid(7), TODAY);
        today.setRecipe(recipe);
        PlannedUse yesterday = plan(uuid(8), TODAY.minusDays(1));
        yesterday.setProduct(milk());
        PlannedUse tomorrow = plan(uuid(9), TODAY.plusDays(1));
        tomorrow.setProduct(milk());
        when(items.findExpiring(HOUSEHOLD_ID, TODAY.plusDays(2))).thenReturn(List.of());
        when(plans.findByHouseholdIdAndStatusOrderByPlannedFor(HOUSEHOLD_ID, PlanStatus.PLANNED))
                .thenReturn(List.of(yesterday, today, tomorrow));

        service.remind(HOUSEHOLD_ID);

        String body = "Mark it as done to remove the products from the fridge.";
        verify(journal, times(1)).notifyOnce(HOUSEHOLD_ID, NotificationType.PLAN, "For today: Pancakes", body, "plan-" + uuid(7));
        verify(journal, times(1)).notifyOnce(HOUSEHOLD_ID, NotificationType.PLAN, "For today: Milk", body, "plan-" + uuid(8));
        verify(journal, never()).notifyOnce(eq(HOUSEHOLD_ID), any(), anyString(), anyString(), eq("plan-" + uuid(9)));
    }

    private static PlannedUse plan(UUID id, LocalDate plannedFor) {
        PlannedUse plan = new PlannedUse();
        plan.setHouseholdId(HOUSEHOLD_ID);
        plan.setPlannedFor(plannedFor);
        plan.setStatus(PlanStatus.PLANNED);
        return withId(plan, id);
    }
}
