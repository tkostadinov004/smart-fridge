package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.payment.TopUpDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.payment.MoneyOverviewDTO;
import bg.sofia.uni.fmi.smartfridge.response.ErrorResponse;
import bg.sofia.uni.fmi.smartfridge.service.contract.PaymentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReportService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/money")
@Tag(name = "Money", description = "Endpoints for the wallet and the spending")
public class MoneyController {

    private final CurrentUser currentUser;
    private final PaymentService payments;
    private final ReportService reports;

    public MoneyController(CurrentUser currentUser, PaymentService payments, ReportService reports) {
        this.currentUser = currentUser;
        this.payments = payments;
        this.reports = reports;
    }

    @Operation(summary = "Get the money overview",
            description = "Retrieves the wallet, the budgets, the spending and the recent payments.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Overview retrieved successfully",
                    content = @Content(schema = @Schema(implementation = MoneyOverviewDTO.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping
    public MoneyOverviewDTO get() {
        return reports.money(currentUser.get().householdId());
    }

    @Operation(summary = "Top up the wallet",
            description = "Adds money to the wallet. Only for the owner. A repeated request id has no further effect.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Wallet topped up successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid request data",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Access denied - only the owner can do this",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/top-up")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void topUp(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Amount and request id", required = true, content = @Content)
            @Valid @RequestBody TopUpDTO request) {
        payments.topUp(currentUser.get(), request.amount(), request.requestId());
    }
}
