package bg.sofia.uni.fmi.smartfridge.dto.output.household;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Household details. The invite code is only shown to the owner.
 */
@Schema(description = "Response body containing detailed information about a household.")
public record HouseholdDetailsDTO(
        @Schema(description = "Name of the household.", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,
        @Schema(description = "Delivery address of the household.", requiredMode = Schema.RequiredMode.REQUIRED)
        String address,
        @Schema(description = "Code with which others can join. Only present for the owner.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String inviteCode,
        @Schema(description = "Members of the household, including the owner.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<HouseholdMemberDTO> members) {
}
