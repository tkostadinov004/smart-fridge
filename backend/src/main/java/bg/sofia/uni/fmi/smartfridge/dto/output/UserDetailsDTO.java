package bg.sofia.uni.fmi.smartfridge.dto.output;

import bg.sofia.uni.fmi.smartfridge.model.AppUser;
import bg.sofia.uni.fmi.smartfridge.model.Household;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;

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
