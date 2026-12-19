package bg.smartfridge.controller;

import bg.smartfridge.controller.common.CurrentUser;
import bg.smartfridge.dto.input.household.UpdateHouseholdDTO;
import bg.smartfridge.dto.output.UserDetailsDTO;
import bg.smartfridge.dto.output.household.HouseholdDetailsDTO;
import bg.smartfridge.dto.output.journal.AuditEntryDTO;
import bg.smartfridge.dto.output.journal.NotificationDTO;
import bg.smartfridge.service.contract.AccountService;
import bg.smartfridge.service.contract.ReportService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class HouseholdController {

    private final CurrentUser currentUser;
    private final AccountService accounts;
    private final ReportService reports;

    public HouseholdController(CurrentUser currentUser, AccountService accounts, ReportService reports) {
        this.currentUser = currentUser;
        this.accounts = accounts;
        this.reports = reports;
    }

    @GetMapping("/me")
    public UserDetailsDTO me() {
        return accounts.me(currentUser.get());
    }

    @GetMapping("/household")
    public HouseholdDetailsDTO household() {
        return accounts.household(currentUser.get());
    }

    @PutMapping("/household")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@Valid @RequestBody UpdateHouseholdDTO request) {
        accounts.updateHousehold(currentUser.get(), request);
    }

    @GetMapping("/notifications")
    public List<NotificationDTO> notifications() {
        return reports.notifications(currentUser.get().householdId());
    }

    @PostMapping("/notifications/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead() {
        reports.markAllRead(currentUser.get().householdId());
    }

    @GetMapping("/audit")
    public List<AuditEntryDTO> audit() {
        return reports.audit(currentUser.get().householdId());
    }
}
