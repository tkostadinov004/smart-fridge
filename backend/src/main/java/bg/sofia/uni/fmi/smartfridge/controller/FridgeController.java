package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.fridge.AddToFridgeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.fridge.ConsumeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.fridge.CorrectBatchDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeChangeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeEventDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.StockDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeService;
import bg.sofia.uni.fmi.smartfridge.service.contract.FridgeViewService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;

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

@RestController
@RequestMapping("/api/fridge")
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

    @GetMapping
    public List<StockDetailsDTO> stock() {
        return views.stock(currentUser.get().householdId());
    }

    @GetMapping("/events")
    public List<FridgeEventDTO> events() {
        return views.events(currentUser.get().householdId());
    }

    @PostMapping("/add")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(@Valid @RequestBody AddToFridgeDTO request) {
        fridge.add(currentUser.get(), request.productId(), request.quantity(), request.brand(), request.expiresOn());
    }

    @PostMapping("/consume")
    public FridgeChangeDTO consume(@Valid @RequestBody ConsumeDTO request) {
        AuthUser user = currentUser.get();
        fridge.consume(user, request.productId(), request.quantity(), request.thrownAway(), request.note());
        return new FridgeChangeDTO(flow.checkStock(user.householdId()));
    }

    @PutMapping("/items/{id}")
    public FridgeChangeDTO correct(@PathVariable Long id, @Valid @RequestBody CorrectBatchDTO request) {
        AuthUser user = currentUser.get();
        fridge.correct(user, id, request.quantity(), request.expiresOn());
        return new FridgeChangeDTO(flow.checkStock(user.householdId()));
    }
}
