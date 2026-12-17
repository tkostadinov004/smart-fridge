package bg.smartfridge.web;

import bg.smartfridge.security.CurrentUser;
import bg.smartfridge.service.ProductService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Каталог с продукти. */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final CurrentUser currentUser;
    private final ProductService products;

    public ProductController(CurrentUser currentUser, ProductService products) {
        this.currentUser = currentUser;
        this.products = products;
    }

    @GetMapping
    public List<Views.ProductView> list() {
        return products.list(currentUser.get().householdId());
    }

    @PostMapping
    public Views.ProductView create(@Valid @RequestBody Requests.NewProduct request) {
        return products.create(currentUser.get(), request);
    }
}
