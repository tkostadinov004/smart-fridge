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
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.service.contract.PolicyService;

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

@RestController
@RequestMapping("/api")
public class PolicyController {

    private final CurrentUser currentUser;
    private final PolicyService policies;
    private final OrderFlowService flow;

    public PolicyController(CurrentUser currentUser, PolicyService policies, OrderFlowService flow) {
        this.currentUser = currentUser;
        this.policies = policies;
        this.flow = flow;
    }

    @GetMapping("/policy")
    public PolicyDetailsDTO get() {
        return policies.get(currentUser.get().householdId());
    }

    @PutMapping("/policy")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void save(@Valid @RequestBody SavePolicyDTO request) {
        policies.save(currentUser.get(), request);
    }

    @PutMapping("/policy/payment")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePayment(@Valid @RequestBody ChangePaymentDTO request) {
        policies.changePayment(currentUser.get(), request);
    }

    @PostMapping("/policy/mandate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void giveMandate(@Valid @RequestBody GiveMandateDTO request) {
        policies.giveMandate(currentUser.get(), request.password());
    }

    @PostMapping("/policy/stop")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stopPayments() {
        policies.stopPayments(currentUser.get());
    }

    @PutMapping("/policy/vacation")
    public FridgeChangeDTO setVacation(@Valid @RequestBody VacationDTO request) {
        AuthUser user = currentUser.get();
        policies.setVacation(user, request.until());
        return new FridgeChangeDTO(flow.checkStock(user.householdId()));
    }

    @PutMapping("/rules/{productId}")
    public FridgeChangeDTO saveRule(@PathVariable Long productId, @Valid @RequestBody SaveStockRuleDTO request) {
        AuthUser user = currentUser.get();
        policies.saveRule(user, productId, request);
        return new FridgeChangeDTO(flow.checkStock(user.householdId()));
    }
}
