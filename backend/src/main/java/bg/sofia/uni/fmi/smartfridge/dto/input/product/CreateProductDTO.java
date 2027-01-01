package bg.sofia.uni.fmi.smartfridge.dto.input.product;

import bg.sofia.uni.fmi.smartfridge.model.product.Category;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request body for adding a household-specific product to the catalog.
 */
@Schema(description = "Request body for adding a household-specific product to the catalog.")
public record CreateProductDTO(
        @NotBlank(message = ValidationConstants.Product.BLANK_NAME) @Size(max = 120)
        @Schema(description = "Name of the product. Must not be blank, must be at most 120 characters and must be unique in the catalog.",
                requiredMode = Schema.RequiredMode.REQUIRED, maxLength = 120, minLength = 1)
        String name,
        @NotNull(message = ValidationConstants.Product.NULL_CATEGORY)
        @Schema(description = "Category of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        Category category,
        @NotNull @Pattern(regexp = ValidationConstants.Product.UNIT_REGEX, message = ValidationConstants.Product.INVALID_UNIT)
        @Schema(description = "Unit of the product. Must be l, kg or pcs.",
                requiredMode = Schema.RequiredMode.REQUIRED, example = "l")
        String unit,
        @Min(1) @Max(3650)
        @Schema(description = "Usual shelf life in days. Must be between 1 and 3650.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        int shelfLifeDays,
        @Size(max = 20)
        @Schema(description = "Barcode of the product. Optional, maximum 20 characters.",
                requiredMode = Schema.RequiredMode.NOT_REQUIRED, maxLength = 20)
        String barcode) {
}
