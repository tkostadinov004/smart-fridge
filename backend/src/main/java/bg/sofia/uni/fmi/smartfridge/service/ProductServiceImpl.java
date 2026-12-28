package bg.sofia.uni.fmi.smartfridge.service;

import bg.sofia.uni.fmi.smartfridge.dto.input.product.CreateProductDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.product.ProductDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductAlreadyExistsException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.merchant.Offer;
import bg.sofia.uni.fmi.smartfridge.model.product.Product;
import bg.sofia.uni.fmi.smartfridge.repository.OfferRepository;
import bg.sofia.uni.fmi.smartfridge.repository.ProductRepository;
import bg.sofia.uni.fmi.smartfridge.service.common.HouseholdGuard;
import bg.sofia.uni.fmi.smartfridge.service.contract.ProductService;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

@Service
public class ProductServiceImpl implements ProductService {

    private final ProductRepository products;
    private final OfferRepository offers;
    private final HouseholdGuard guard;

    public ProductServiceImpl(HouseholdGuard guard, ProductRepository products, OfferRepository offers) {
        this.guard = guard;
        this.products = products;
        this.offers = offers;
    }

    @Transactional(readOnly = true)
    @Override
    public List<ProductDetailsDTO> list(Long householdId) {
        List<Product> visible = products.findVisible(householdId);
        Map<Long, List<Offer>> byProduct = offers.findForProducts(visible.stream().map(Product::getId).toList()).stream()
                .collect(Collectors.groupingBy(offer -> offer.getProduct().getId()));
        return visible.stream().map(product -> view(product, byProduct.getOrDefault(product.getId(), List.of()))).toList();
    }

    @Transactional
    @Override
    public ProductDetailsDTO create(AuthUser user, CreateProductDTO request) {
        guard.lock(user.householdId());
        boolean exists = products.findVisible(user.householdId()).stream()
                .anyMatch(product -> product.getName().equalsIgnoreCase(request.name().trim()));
        if (exists) {
            throw new ProductAlreadyExistsException(ExceptionMessages.Product.productAlreadyExists(request.name().trim()));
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

    private static ProductDetailsDTO view(Product product, List<Offer> offers) {
        List<String> brands = List.copyOf(offers.stream().map(Offer::getBrand).collect(Collectors.toCollection(TreeSet::new)));
        return ProductDetailsDTO.from(product, brands);
    }
}
