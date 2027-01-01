package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.ChangePaymentDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.GiveMandateDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.SavePolicyDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.SaveStockRuleDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.VacationDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeChangeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.policy.PolicyDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.response.ErrorResponse;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.service.contract.PolicyService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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

import java.util.UUID;

@RestController
@RequestMapping("/api")
@Tag(name = "Policy", description = "Endpoints for spending, autonomy and refill rules")
public class PolicyController {

    private final CurrentUser currentUser;
    private final PolicyService policies;
    private final OrderFlowService flow;

    public PolicyController(CurrentUser currentUser, PolicyService policies, OrderFlowService flow) {
        this.currentUser = currentUser;
        this.policies = policies;
        this.flow = flow;
    }

    @Operation(summary = "Get the rules",
            description = "Retrieves the rules of the household, its payment method and all merchants.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Rules retrieved successfully",
                    content = @Content(schema = @Schema(implementation = PolicyDetailsDTO.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping("/policy")
    public PolicyDetailsDTO get() {
        return policies.get(currentUser.get().householdId());
    }

    @Operation(summary = "Update the rules",
            description = "Replaces the spending and autonomy rules. Only for the owner, confirmed with a password.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Rules updated successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid request data or unknown merchant",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - not the owner, or wrong password",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PutMapping("/policy")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "New rules", required = true, content = @Content)
            @Valid @RequestBody SavePolicyDTO request) {
        policies.save(currentUser.get(), request);
    }

    @Operation(summary = "Change the payment method",
            description = "Changes the payment method of the household. Only for the owner, confirmed with a password.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Payment method changed successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid request data or unknown card",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - not the owner, or wrong password",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PutMapping("/policy/payment")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePayment(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "New payment method", required = true, content = @Content)
            @Valid @RequestBody ChangePaymentDTO request) {
        policies.changePayment(currentUser.get(), request);
    }

    @Operation(summary = "Consent to automatic payments",
            description = "Allows the system to pay on its own within the rules. Only for the owner, confirmed with a password.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Consent given successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid request data",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - not the owner, or wrong password",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/policy/mandate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void giveMandate(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Password confirmation", required = true, content = @Content)
            @Valid @RequestBody GiveMandateDTO request) {
        policies.giveMandate(currentUser.get(), request.password());
    }

    @Operation(summary = "Stop automatic payments",
            description = "Withdraws the consent for automatic payments. Scheduled orders wait for approval. Only for the owner.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Automatic payments stopped successfully",
                    content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - only the owner can do this",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/policy/stop")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stopPayments() {
        policies.stopPayments(currentUser.get());
    }

    @Operation(summary = "Set vacation mode",
            description = "Pauses automatic orders until a date, or turns vacation mode off, and then orders the products that are low. Only for the owner.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Vacation mode set successfully",
                    content = @Content(schema = @Schema(implementation = FridgeChangeDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request data or a date in the past",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - only the owner can do this",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PutMapping("/policy/vacation")
    public FridgeChangeDTO setVacation(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Last day of the vacation", required = true, content = @Content)
            @Valid @RequestBody VacationDTO request) {
        AuthUser user = currentUser.get();
        policies.setVacation(user, request.until());
        return new FridgeChangeDTO(flow.checkStock(user.householdId()));
    }

    @Operation(summary = "Save a refill rule",
            description = "Creates or replaces the automatic refill rule of a product and orders the products that are low. Only for the owner.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Refill rule saved successfully",
                    content = @Content(schema = @Schema(implementation = FridgeChangeDTO.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request data or refill amount",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - only the owner can do this",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Product not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PutMapping("/rules/{productId}")
    public FridgeChangeDTO saveRule(
            @Parameter(description = "UUID of the product", required = true) @PathVariable UUID productId,
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Refill rule data", required = true, content = @Content)
            @Valid @RequestBody SaveStockRuleDTO request) {
        AuthUser user = currentUser.get();
        policies.saveRule(user, productId, request);
        return new FridgeChangeDTO(flow.checkStock(user.householdId()));
    }
}
