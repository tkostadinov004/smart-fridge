package bg.smartfridge.service;

import bg.smartfridge.dto.input.product.CreateProductDTO;
import bg.smartfridge.dto.output.product.ProductDetailsDTO;
import bg.smartfridge.exception.product.ProductAlreadyExistsException;
import bg.smartfridge.model.auth.AuthUser;
import bg.smartfridge.model.merchant.Offer;
import bg.smartfridge.model.product.Product;
import bg.smartfridge.repository.OfferRepository;
import bg.smartfridge.repository.ProductRepository;
import bg.smartfridge.service.contract.ProductService;
import bg.smartfridge.utils.messages.ExceptionMessages;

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

    public ProductServiceImpl(ProductRepository products, OfferRepository offers) {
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
