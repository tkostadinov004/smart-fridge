package bg.sofia.uni.fmi.smartfridge.dto.input.policy;

import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for consenting to automatic payments.
 */
public record GiveMandateDTO(
        @NotBlank(message = ValidationConstants.CONFIRM_PASSWORD) String password) {
}
