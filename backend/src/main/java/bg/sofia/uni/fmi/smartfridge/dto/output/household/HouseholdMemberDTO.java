package bg.sofia.uni.fmi.smartfridge.dto.output.household;

import bg.sofia.uni.fmi.smartfridge.model.AppUser;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.UUID;

/**
 * A member of the household.
 */
@Schema(description = "Response body containing information about a member of a household.")
public record HouseholdMemberDTO(
        @Schema(description = "UUID of the user.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "Display name of the user.", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,
        @Schema(description = "Email address of the user.",
                requiredMode = Schema.RequiredMode.REQUIRED, format = "email")
        String email,
        @Schema(description = "Role of the user in the household.", requiredMode = Schema.RequiredMode.REQUIRED)
        Role role) {

    public static HouseholdMemberDTO from(AppUser user) {
        return new HouseholdMemberDTO(user.getId(), user.getDisplayName(), user.getEmail(), user.getRole());
    }
}
