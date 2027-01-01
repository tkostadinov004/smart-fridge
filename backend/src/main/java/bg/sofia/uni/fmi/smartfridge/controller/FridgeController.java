package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.fridge.AddToFridgeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.fridge.ConsumeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.fridge.CorrectBatchDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeChangeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeEventDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.StockDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.response.ErrorResponse;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeViewService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/fridge")
@Tag(name = "Fridge", description = "Endpoints for the contents of the fridge")
public class FridgeController {

    private final CurrentUser currentUser;
    private final FridgeService fridge;
    private final FridgeViewService views;
    private final OrderFlowService flow;

    public FridgeController(CurrentUser currentUser, FridgeService fridge, FridgeViewService views,
                            OrderFlowService flow) {
        this.currentUser = currentUser;
        this.fridge = fridge;
        this.views = views;
        this.flow = flow;
    }

    @Operation(summary = "Get the stock",
            description = "Retrieves all products of the household with their quantity, batches and refill rule.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Stock retrieved successfully",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = StockDetailsDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping
    public List<StockDetailsDTO> stock() {
        return views.stock(currentUser.get().householdId());
    }

    @Operation(summary = "Get the fridge history",
            description = "Retrieves the changes to the fridge in the last 30 days, at most 200.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "History retrieved successfully",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = FridgeEventDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping("/events")
    public List<FridgeEventDTO> events() {
        return views.events(currentUser.get().householdId());
    }

    @Operation(summary = "Add a product to the fridge", description = "Puts a new batch of a product in the fridge.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Product added successfully",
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
    @PostMapping("/add")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Product, quantity and optional brand and expiry date", required = true, content = @Content)
            @Valid @RequestBody AddToFridgeDTO request) {
        fridge.add(currentUser.get(), request.productId(), request.quantity(), request.brand(), request.expiresOn());
    }

    @Operation(summary = "Take a product out of the fridge",
            description = "Takes a quantity out of the batches that expire first and orders the products that are low.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Product taken out successfully",
                    content = @Content(schema = @Schema(implementation = FridgeChangeDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request data",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "409", description = "Not enough of the product in the fridge",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/consume")
    public FridgeChangeDTO consume(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Product and quantity to take out", required = true, content = @Content)
            @Valid @RequestBody ConsumeDTO request) {
        AuthUser user = currentUser.get();
        fridge.consume(user, request.productId(), request.quantity(), request.thrownAway(), request.note());
        return new FridgeChangeDTO(flow.checkStock(user.householdId()));
    }

    @Operation(summary = "Correct a batch",
            description = "Corrects the quantity and expiry date of a batch and orders the products that are low. A quantity of 0 removes the batch.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Batch corrected successfully",
                    content = @Content(schema = @Schema(implementation = FridgeChangeDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request data",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Batch not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PutMapping("/items/{id}")
    public FridgeChangeDTO correct(
            @Parameter(description = "UUID of the batch", required = true) @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Actual quantity and expiry date", required = true, content = @Content)
            @Valid @RequestBody CorrectBatchDTO request) {
        AuthUser user = currentUser.get();
        fridge.correct(user, id, request.quantity(), request.expiresOn());
        return new FridgeChangeDTO(flow.checkStock(user.householdId()));
    }
}
