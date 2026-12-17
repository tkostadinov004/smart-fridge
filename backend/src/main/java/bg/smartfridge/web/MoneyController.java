package bg.smartfridge.web;

import bg.smartfridge.security.CurrentUser;
import bg.smartfridge.service.PaymentService;
import bg.smartfridge.service.ReportService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Портфейл и разходи. */
@RestController
@RequestMapping("/api/money")
public class MoneyController {

    private final CurrentUser currentUser;
    private final PaymentService payments;
    private final ReportService reports;

    public MoneyController(CurrentUser currentUser, PaymentService payments, ReportService reports) {
        this.currentUser = currentUser;
        this.payments = payments;
        this.reports = reports;
    }

    @GetMapping
    public Views.MoneyView get() {
        return reports.money(currentUser.get().householdId());
    }

    @PostMapping("/top-up")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void topUp(@Valid @RequestBody Requests.TopUp request) {
        payments.topUp(currentUser.get(), request.amount(), request.requestId());
    }
}
