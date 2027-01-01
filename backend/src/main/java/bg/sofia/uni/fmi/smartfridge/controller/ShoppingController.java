package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.shopping.AddToShoppingListDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.shopping.OrderNowDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeChangeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.shopping.ShoppingListDTO;
import bg.sofia.uni.fmi.smartfridge.response.ErrorResponse;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReplenishmentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ShoppingService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/shopping")
@Tag(name = "Shopping", description = "Endpoints for the shopping list")
public class ShoppingController {

    private final CurrentUser currentUser;
    private final ShoppingService shopping;
    private final ReplenishmentService replenishment;

    public ShoppingController(CurrentUser currentUser, ShoppingService shopping, ReplenishmentService replenishment) {
        this.currentUser = currentUser;
        this.shopping = shopping;
        this.replenishment = replenishment;
    }

    @Operation(summary = "Get the shopping list",
            description = "Retrieves the low products, the shopping list and what each allowed merchant would charge.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Shopping list retrieved successfully",
                    content = @Content(schema = @Schema(implementation = ShoppingListDTO.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping
    public ShoppingListDTO get() {
        return shopping.get(currentUser.get());
    }

    @Operation(summary = "Add to the shopping list",
            description = "Adds a product to the shopping list. Items from members are suggestions until the owner accepts them.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Item added successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid request data",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Product, quantity and optional note", required = true, content = @Content)
            @Valid @RequestBody AddToShoppingListDTO request) {
        shopping.add(currentUser.get(), request.productId(), request.quantity(), request.note());
    }

    @Operation(summary = "Accept a suggestion",
            description = "Accepts an item that a member suggested. Only for the owner.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Suggestion accepted successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid UUID",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - only the owner can do this",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Item not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/{id}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accept(
            @Parameter(description = "UUID of the item", required = true) @PathVariable UUID id) {
        shopping.accept(currentUser.get(), id);
    }

    @Operation(summary = "Remove from the shopping list",
            description = "Removes an item. Members can only remove suggestions.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Item removed successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid UUID",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - members can only remove suggestions",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Item not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Item is already in an order",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(
            @Parameter(description = "UUID of the item", required = true) @PathVariable UUID id) {
        shopping.remove(currentUser.get(), id);
    }

    @Operation(summary = "Order the shopping list",
            description = "Creates an order from the shopping list and the low products. The order waits for the approval of the owner.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order created successfully",
                    content = @Content(schema = @Schema(implementation = FridgeChangeDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request data or merchant that is not allowed",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "409", description = "Nothing to order, or no merchant can take the order",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/order")
    public FridgeChangeDTO order(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Optional budget and merchant", required = true, content = @Content)
            @Valid @RequestBody OrderNowDTO request) {
        return new FridgeChangeDTO(replenishment.orderNow(currentUser.get(), request.maxTotal(), request.merchantId()));
    }
}
