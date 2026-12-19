package bg.smartfridge.dto.output.household;

import bg.smartfridge.model.AppUser;
import bg.smartfridge.model.auth.Role;

/**
 * A member of the household.
 */
public record HouseholdMemberDTO(
        Long id,
        String name,
        String email,
        Role role) {

    public static HouseholdMemberDTO from(AppUser user) {
        return new HouseholdMemberDTO(user.getId(), user.getDisplayName(), user.getEmail(), user.getRole());
    }
}
