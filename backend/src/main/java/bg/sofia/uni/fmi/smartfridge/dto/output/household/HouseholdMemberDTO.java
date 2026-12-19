package bg.sofia.uni.fmi.smartfridge.dto.output.household;

import bg.sofia.uni.fmi.smartfridge.model.AppUser;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;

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
