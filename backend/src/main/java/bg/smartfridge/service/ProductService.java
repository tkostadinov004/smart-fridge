package bg.smartfridge.service;

import bg.smartfridge.domain.Offer;
import bg.smartfridge.domain.Product;
import bg.smartfridge.repo.OfferRepository;
import bg.smartfridge.repo.ProductRepository;
import bg.smartfridge.security.AuthUser;
import bg.smartfridge.web.Requests;
import bg.smartfridge.web.Views;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

/** Каталогът: общите продукти и тези, които домакинството си е добавило. */
@Service
public class ProductService {

    private final ProductRepository products;
    private final OfferRepository offers;

    public ProductService(ProductRepository products, OfferRepository offers) {
        this.products = products;
        this.offers = offers;
    }

    @Transactional(readOnly = true)
    public List<Views.ProductView> list(Long householdId) {
        List<Product> visible = products.findVisible(householdId);
        Map<Long, List<Offer>> byProduct = offers.findForProducts(visible.stream().map(Product::getId).toList()).stream()
                .collect(Collectors.groupingBy(offer -> offer.getProduct().getId()));
        return visible.stream().map(product -> view(product, byProduct.getOrDefault(product.getId(), List.of()))).toList();
    }

    @Transactional
    public Views.ProductView create(AuthUser user, Requests.NewProduct request) {
        boolean exists = products.findVisible(user.householdId()).stream()
                .anyMatch(product -> product.getName().equalsIgnoreCase(request.name().trim()));
        if (exists) {
            throw BusinessException.conflict("„" + request.name().trim() + "“ вече е в каталога.");
        }
        Product product = new Product();
        product.setHouseholdId(user.householdId());
        product.setName(request.name().trim());
        product.setCategory(request.category());
        product.setUnit(request.unit());
        product.setShelfLifeDays(request.shelfLifeDays());
        product.setBarcode(request.barcode() == null || request.barcode().isBlank() ? null : request.barcode().trim());
        products.save(product);
        return view(product, List.of());
    }

    private static Views.ProductView view(Product product, List<Offer> offers) {
        List<String> brands = List.copyOf(offers.stream().map(Offer::getBrand).collect(Collectors.toCollection(TreeSet::new)));
        return new Views.ProductView(product.getId(), product.getName(), product.getCategory(), product.getUnit(),
                product.getBarcode(), product.getVessel(), product.isAgeRestricted(), product.allergenSet(),
                product.getShelfLifeDays(), brands);
    }
}
