package bg.sofia.uni.fmi.smartfridge.service.common;

import bg.sofia.uni.fmi.smartfridge.exception.household.HouseholdNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.Household;
import bg.sofia.uni.fmi.smartfridge.repository.HouseholdRepository;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static bg.sofia.uni.fmi.smartfridge.TestData.HOUSEHOLD_ID;
import static bg.sofia.uni.fmi.smartfridge.TestData.household;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class HouseholdGuardTests {
    @Mock
    private HouseholdRepository households;

    @InjectMocks
    private HouseholdGuard guard;

    @Test
    void testLock_ThrowsOnNonexistentHousehold() {
        when(households.lockById(HOUSEHOLD_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> guard.lock(HOUSEHOLD_ID))
                .hasMessage(ExceptionMessages.Household.householdNotFound())
                .isExactlyInstanceOf(HouseholdNotFoundException.class);
    }

    @Test
    void testLock_ReturnsLockedHousehold() {
        Household household = household();
        when(households.lockById(HOUSEHOLD_ID)).thenReturn(Optional.of(household));

        assertSame(household, guard.lock(HOUSEHOLD_ID));
    }
}
