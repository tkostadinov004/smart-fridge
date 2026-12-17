package bg.smartfridge.web;

import bg.smartfridge.security.AuthUser;
import bg.smartfridge.security.CurrentUser;
import bg.smartfridge.service.OrderFlow;
import bg.smartfridge.service.PolicyService;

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

/** Правила, съгласие и начин на плащане. */
@RestController
@RequestMapping("/api")
public class PolicyController {

    private final CurrentUser currentUser;
    private final PolicyService policies;
    private final OrderFlow flow;

    public PolicyController(CurrentUser currentUser, PolicyService policies, OrderFlow flow) {
        this.currentUser = currentUser;
        this.policies = policies;
        this.flow = flow;
    }

    @GetMapping("/policy")
    public Views.PolicyView get() {
        return policies.get(currentUser.get().householdId());
    }

    @PutMapping("/policy")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@Valid @RequestBody Requests.SavePolicy request) {
        policies.save(currentUser.get(), request);
    }

    @PutMapping("/policy/payment")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePayment(@Valid @RequestBody Requests.ChangePayment request) {
        policies.changePayment(currentUser.get(), request);
    }

    @PostMapping("/policy/mandate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void giveMandate(@Valid @RequestBody Requests.GiveMandate request) {
        policies.giveMandate(currentUser.get(), request.password());
    }

    @PostMapping("/policy/stop")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stopPayments() {
        policies.stopPayments(currentUser.get());
    }

    @PutMapping("/policy/vacation")
    public Views.FridgeChange setVacation(@Valid @RequestBody Requests.Vacation request) {
        AuthUser user = currentUser.get();
        policies.setVacation(user, request.until());
        return new Views.FridgeChange(flow.checkStock(user.householdId()));
    }

    @PutMapping("/rules/{productId}")
    public Views.FridgeChange saveRule(@PathVariable Long productId, @Valid @RequestBody Requests.SaveRule request) {
        AuthUser user = currentUser.get();
        policies.saveRule(user, productId, request);
        return new Views.FridgeChange(flow.checkStock(user.householdId()));
    }
}
