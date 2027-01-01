package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.CancelOrderDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.DeliverOrderDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.EditOrderDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.LinePacksDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.RefundOrderDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderSummaryDTO;
import bg.sofia.uni.fmi.smartfridge.response.ErrorResponse;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderExecutionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/orders")
@Tag(name = "Order", description = "Endpoints for order-related operations")
public class OrderController {

    private final CurrentUser currentUser;
    private final OrderService orders;
    private final OrderFlowService flow;
    private final OrderExecutionService executor;

    public OrderController(CurrentUser currentUser, OrderService orders, OrderFlowService flow, OrderExecutionService executor) {
        this.currentUser = currentUser;
        this.orders = orders;
        this.flow = flow;
        this.executor = executor;
    }

    @Operation(summary = "Get all orders", description = "Retrieves all orders of the household.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Orders retrieved successfully",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = OrderSummaryDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping
    public List<OrderSummaryDTO> list() {
        return orders.list(currentUser.get().householdId());
    }

    @Operation(summary = "Get order by UUID",
            description = "Retrieves an order with its lines, rule checks and payments.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order retrieved successfully",
                    content = @Content(schema = @Schema(implementation = OrderDetailsDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid UUID",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping("/{id}")
    public OrderDetailsDTO get(
            @Parameter(description = "UUID of the order", required = true) @PathVariable UUID id) {
        return orders.get(currentUser.get().householdId(), id);
    }

    @Operation(summary = "Update an order",
            description = "Changes the packs of an order that is not paid yet and checks the rules again. Only for the owner.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order updated successfully",
                    content = @Content(schema = @Schema(implementation = OrderDetailsDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request data, no lines left or below the minimum of the merchant",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - only the owner can do this",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Order is already paid or cancelled",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PutMapping("/{id}")
    public OrderDetailsDTO edit(
            @Parameter(description = "UUID of the order", required = true) @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "New number of packs per line", required = true, content = @Content)
            @Valid @RequestBody EditOrderDTO request) {
        orders.edit(currentUser.get(), id, packs(request.lines()));
        return get(id);
    }

    @Operation(summary = "Approve an order",
            description = "Pays and places an order. Only for the owner. A declined payment or missing stock does not return an error: the order is returned with its new status and a failure note.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order processed, see its status for the result",
                    content = @Content(schema = @Schema(implementation = OrderDetailsDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid UUID",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - only the owner can do this",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Order is cancelled",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/{id}/approve")
    public OrderDetailsDTO approve(
            @Parameter(description = "UUID of the order", required = true) @PathVariable UUID id) {
        flow.approve(currentUser.get(), id);
        return get(id);
    }

    @Operation(summary = "Cancel an order",
            description = "Cancels an order that is not shipped yet, releases the payment and pauses automatic orders of its products. Only for the owner.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Order cancelled successfully",
                    content = @Content(schema = @Schema(implementation = OrderDetailsDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request data",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - only the owner can do this",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Order is already sent",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/{id}/cancel")
    public OrderDetailsDTO cancel(
            @Parameter(description = "UUID of the order", required = true) @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "For how long to pause automatic orders", required = true, content = @Content)
            @Valid @RequestBody CancelOrderDTO request) {
        executor.cancel(currentUser.get(), id, request.snoozeDays());
        return get(id);
    }

    @Operation(summary = "Confirm a delivery", description = "Charges the delivered packs and puts them in the fridge.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Delivery confirmed successfully",
                    content = @Content(schema = @Schema(implementation = OrderDetailsDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request data or more packs than ordered",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Order is not paid",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/{id}/deliver")
    public OrderDetailsDTO deliver(
            @Parameter(description = "UUID of the order", required = true) @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Packs that were delivered", required = true, content = @Content)
            @Valid @RequestBody DeliverOrderDTO request) {
        executor.deliver(currentUser.get(), id, packs(request.lines()));
        return get(id);
    }

    @Operation(summary = "Return packs of an order",
            description = "Refunds packs of a delivered order. Only for the owner. A repeated request id has no further effect.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Packs refunded successfully",
                    content = @Content(schema = @Schema(implementation = OrderDetailsDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request data, nothing to return or more packs than delivered",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - only the owner can do this",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Order not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "Order is not delivered",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/{id}/refund")
    public OrderDetailsDTO refund(
            @Parameter(description = "UUID of the order", required = true) @PathVariable UUID id,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Packs to return, reason and request id", required = true, content = @Content)
            @Valid @RequestBody RefundOrderDTO request) {
        executor.refund(currentUser.get(), id, packs(request.lines()), request.reason(), request.requestId());
        return get(id);
    }

    private static Map<UUID, Integer> packs(List<LinePacksDTO> lines) {
        return lines.stream().collect(Collectors.toMap(LinePacksDTO::lineId, LinePacksDTO::packs, (a, b) -> b));
    }
}
