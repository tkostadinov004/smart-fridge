package bg.smartfridge.dto.input.product;

import bg.smartfridge.model.product.Category;
import bg.smartfridge.utils.messages.ValidationConstants;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request body for adding a household-specific product to the catalog.
 */
public record CreateProductDTO(
        @NotBlank(message = ValidationConstants.Product.BLANK_NAME) @Size(max = 120) String name,
        @NotNull(message = ValidationConstants.Product.NULL_CATEGORY) Category category,
        @NotNull @Pattern(regexp = ValidationConstants.Product.UNIT_REGEX, message = ValidationConstants.Product.INVALID_UNIT) String unit,
        @Min(1) @Max(3650) int shelfLifeDays,
        @Size(max = 20) String barcode) {
}
