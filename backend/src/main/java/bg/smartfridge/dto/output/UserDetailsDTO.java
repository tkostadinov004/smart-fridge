package bg.smartfridge.dto.output;

import bg.smartfridge.model.AppUser;
import bg.smartfridge.model.Household;
import bg.smartfridge.model.auth.Role;

/**
 * Details of the logged-in user.
 */
public record UserDetailsDTO(
        Long id,
        String name,
        String email,
        Role role,
        String householdName,
        String address) {

    public static UserDetailsDTO from(AppUser user, Household household) {
        return new UserDetailsDTO(user.getId(), user.getDisplayName(), user.getEmail(), user.getRole(),
                household.getName(), household.getAddress());
    }
}
