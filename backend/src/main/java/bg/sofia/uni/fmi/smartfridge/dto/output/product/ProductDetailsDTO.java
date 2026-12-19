package bg.sofia.uni.fmi.smartfridge.dto.output.product;

import bg.sofia.uni.fmi.smartfridge.model.product.Allergen;
import bg.sofia.uni.fmi.smartfridge.model.product.Category;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;

import java.util.List;
import java.util.Set;

/**
 * A catalog product together with the brands merchants offer.
 */
public record ProductDetailsDTO(
        Long id,
        String name,
        Category category,
        String unit,
        String barcode,
        String vessel,
        boolean ageRestricted,
        Set<Allergen> allergens,
        int shelfLifeDays,
        List<String> brands) {

    public static ProductDetailsDTO from(Product product, List<String> brands) {
        return new ProductDetailsDTO(product.getId(), product.getName(), product.getCategory(), product.getUnit(),
                product.getBarcode(), product.getVessel(), product.isAgeRestricted(), product.allergenSet(),
                product.getShelfLifeDays(), brands);
    }
}
