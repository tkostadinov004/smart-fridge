package bg.sofia.uni.fmi.smartfridge.dto.input.household;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request body for changing the household name and delivery address.
 */
@Schema(description = "Request body for changing the household name and delivery address.")
public record UpdateHouseholdDTO(
        @NotBlank(message = ValidationConstants.Household.BLANK_NAME) @Size(max = 120)
        @Schema(description = "Name of the household. Must not be blank and must be at most 120 characters.",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 120, minLength = 1)
        String name,
        @NotBlank(message = ValidationConstants.Household.BLANK_ADDRESS) @Size(max = 300)
        @Schema(description = "Delivery address. Must not be blank and must be at most 300 characters.",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 300, minLength = 1)
        String address,
        @NotBlank(message = ValidationConstants.CONFIRM_PASSWORD)
        @Schema(description = "Password of the logged-in user, as confirmation. Must not be blank.",
                requiredMode = Schema.RequiredMode.REQUIRED, minLength = 1)
        String password) {
}
