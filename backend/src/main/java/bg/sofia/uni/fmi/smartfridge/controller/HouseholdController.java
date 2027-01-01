package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.household.UpdateHouseholdDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.UserDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.household.HouseholdDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.journal.AuditEntryDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.journal.NotificationDTO;
import bg.sofia.uni.fmi.smartfridge.response.ErrorResponse;
import bg.sofia.uni.fmi.smartfridge.service.contract.AccountService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReportService;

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
import org.springframework.web.bind.annotation.DeleteMapping;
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
@RequestMapping("/api")
@Tag(name = "Household", description = "Endpoints for the logged-in user, the household, notifications and the audit log")
public class HouseholdController {

    private final CurrentUser currentUser;
    private final AccountService accounts;
    private final ReportService reports;

    public HouseholdController(CurrentUser currentUser, AccountService accounts, ReportService reports) {
        this.currentUser = currentUser;
        this.accounts = accounts;
        this.reports = reports;
    }

    @Operation(summary = "Get the current user", description = "Retrieves the logged-in user.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User retrieved successfully",
                    content = @Content(schema = @Schema(implementation = UserDetailsDTO.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials, or the account no longer exists",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping("/me")
    public UserDetailsDTO me() {
        return accounts.me(currentUser.get());
    }

    @Operation(summary = "Get the household",
            description = "Retrieves the household and its members. The invite code is only shown to the owner.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Household retrieved successfully",
                    content = @Content(schema = @Schema(implementation = HouseholdDetailsDTO.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping("/household")
    public HouseholdDetailsDTO household() {
        return accounts.household(currentUser.get());
    }

    @Operation(summary = "Update the household",
            description = "Changes the name and delivery address of the household. Only for the owner, confirmed with a password.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Household updated successfully",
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
    @PutMapping("/household")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "Household update data", required = true, content = @Content)
            @Valid @RequestBody UpdateHouseholdDTO request) {
        accounts.updateHousehold(currentUser.get(), request);
    }

    @Operation(summary = "Get the notifications",
            description = "Retrieves the last 60 notifications that were not removed, newest first.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Notifications retrieved successfully",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = NotificationDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping("/notifications")
    public List<NotificationDTO> notifications() {
        return reports.notifications(currentUser.get().householdId());
    }

    @Operation(summary = "Mark all notifications as read",
            description = "Marks every notification of the household as read.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Notifications marked as read",
                    content = @Content),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/notifications/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead() {
        reports.markAllRead(currentUser.get().householdId());
    }

    @Operation(summary = "Mark a notification as read", description = "Marks one notification as read.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Notification marked as read",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid UUID",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Notification not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/notifications/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(
            @Parameter(description = "UUID of the notification", required = true) @PathVariable UUID id) {
        reports.markRead(currentUser.get().householdId(), id);
    }

    @Operation(summary = "Remove a notification", description = "Removes a notification from the list.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Notification removed successfully",
                    content = @Content),
            @ApiResponse(responseCode = "400", description = "Invalid UUID",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Notification not found",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @DeleteMapping("/notifications/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void dismiss(
            @Parameter(description = "UUID of the notification", required = true) @PathVariable UUID id) {
        reports.dismiss(currentUser.get().householdId(), id);
    }

    @Operation(summary = "Get the audit log",
            description = "Retrieves the last 200 entries of the audit log, newest first.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Audit log retrieved successfully",
                    content = @Content(array = @ArraySchema(schema = @Schema(implementation = AuditEntryDTO.class)))),
            @ApiResponse(responseCode = "401", description = "Unauthorized - invalid or missing auth credentials",
                    content = @Content),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @GetMapping("/audit")
    public List<AuditEntryDTO> audit() {
        return reports.audit(currentUser.get().householdId());
    }
}
