package bg.sofia.uni.fmi.smartfridge.dto.output.product;

import bg.sofia.uni.fmi.smartfridge.model.product.Allergen;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * A catalog product together with the brands merchants offer.
 */
@Schema(description = "Response body containing detailed information about a catalog product.")
public record ProductDetailsDTO(
        @Schema(description = "UUID of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        UUID id,
        @Schema(description = "Name of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        String name,
        @Schema(description = "Category of the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        Category category,
        @Schema(description = "Unit of the product (l, kg or pcs).", requiredMode = Schema.RequiredMode.REQUIRED)
        String unit,
        @Schema(description = "Barcode of the product.", requiredMode = Schema.RequiredMode.NOT_REQUIRED)
        String barcode,
        @Schema(description = "Container the product is drawn in (e.g., BOX).",
                requiredMode = Schema.RequiredMode.REQUIRED)
        String vessel,
        @Schema(description = "Indicates whether the product is age-restricted.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        boolean ageRestricted,
        @Schema(description = "Allergens in the product.", requiredMode = Schema.RequiredMode.REQUIRED)
        Set<Allergen> allergens,
        @Schema(description = "Usual shelf life, in days.", requiredMode = Schema.RequiredMode.REQUIRED)
        int shelfLifeDays,
        @Schema(description = "Brands the merchants offer, in alphabetical order.",
                requiredMode = Schema.RequiredMode.REQUIRED)
        List<String> brands) {

    public static ProductDetailsDTO from(Product product, List<String> brands) {
        return new ProductDetailsDTO(product.getId(), product.getName(), product.getCategory(), product.getUnit(),
                product.getBarcode(), product.getVessel(), product.isAgeRestricted(), product.allergenSet(),
                product.getShelfLifeDays(), brands);
    }
}
