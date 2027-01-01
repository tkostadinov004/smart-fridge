package bg.sofia.uni.fmi.smartfridge.dto.output;

import bg.sofia.uni.fmi.smartfridge.model.AppUser;
import bg.sofia.uni.fmi.smartfridge.model.Household;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/**
 * Details of the logged-in user.
 */
@Schema(description = "Response body containing detailed information about the logged-in user.")
public record UserDetailsDTO(
        @Schema(description = "UUID of the user.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "Display name of the user.", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,
        @Schema(description = "Email address of the user.",
                requiredMode = Schema.RequiredMode.REQUIRED, format = "email")
        String email,
        @Schema(description = "Role of the user in the household.", requiredMode = Schema.RequiredMode.REQUIRED)
        Role role,
        @Schema(description = "Name of the household.", requiredMode = Schema.RequiredMode.REQUIRED)
        String householdName,
        @Schema(description = "Delivery address of the household.", requiredMode = Schema.RequiredMode.REQUIRED)
        String address) {

    public static UserDetailsDTO from(AppUser user, Household household) {
        return new UserDetailsDTO(user.getId(), user.getDisplayName(), user.getEmail(), user.getRole(),
                household.getName(), household.getAddress());
    }
}
