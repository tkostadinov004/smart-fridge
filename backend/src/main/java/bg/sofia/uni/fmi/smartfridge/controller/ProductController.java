package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.product.CreateProductDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.product.ProductDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.service.contract.ProductService;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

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
    public List<ProductDetailsDTO> list() {
        return products.list(currentUser.get().householdId());
    }

    @PostMapping
    public ProductDetailsDTO create(@Valid @RequestBody CreateProductDTO request) {
        return products.create(currentUser.get(), request);
    }
}
