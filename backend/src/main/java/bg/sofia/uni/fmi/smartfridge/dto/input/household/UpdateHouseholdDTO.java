package bg.sofia.uni.fmi.smartfridge.dto.input.household;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for changing the household name and delivery address.
 */
public record UpdateHouseholdDTO(
        @NotBlank(message = ValidationConstants.Household.BLANK_NAME) @Size(max = 120) String name,
        @NotBlank(message = ValidationConstants.Household.BLANK_ADDRESS) @Size(max = 300) String address,
        @NotBlank(message = ValidationConstants.CONFIRM_PASSWORD) String password) {
}
