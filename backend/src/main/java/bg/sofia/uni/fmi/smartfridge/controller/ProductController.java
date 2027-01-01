package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.product.CreateProductDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.product.ProductDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.response.ErrorResponse;
import bg.sofia.uni.fmi.smartfridge.service.contract.ProductService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@Tag(name = "Product", description = "Endpoints for the product catalog")
public class ProductController {

    private final CurrentUser currentUser;
    private final ProductService products;

    public ProductController(CurrentUser currentUser, ProductService products) {
        this.currentUser = currentUser;
        this.products = products;
    }

    @Operation(summary = "Get all products",
            description = "Retrieves the shared products and the ones of the household, with the brands merchants offer.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Products retrieved successfully",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = ProductDetailsDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping
    public List<ProductDetailsDTO> list() {
        return products.list(currentUser.get().householdId());
    }

    @Operation(summary = "Create product", description = "Adds a product that only the household can see.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product created successfully",
                    content = @Content(schema = @Schema(implementation = ProductDetailsDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request data",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "409", description = "A product with the provided name already exists",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping
    public ProductDetailsDTO create(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Product creation data", required = true, content = @Content)
            @Valid @RequestBody CreateProductDTO request) {
        return products.create(currentUser.get(), request);
    }
}
