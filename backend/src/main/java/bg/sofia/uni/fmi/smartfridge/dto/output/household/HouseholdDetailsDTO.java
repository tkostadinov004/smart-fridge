package bg.sofia.uni.fmi.smartfridge.dto.output.household;

import java.util.List;

/**
 * Household details. The invite code is only shown to the owner.
 */
public record HouseholdDetailsDTO(
        String name,
        String address,
        String inviteCode,
        List<HouseholdMemberDTO> members) {
}
