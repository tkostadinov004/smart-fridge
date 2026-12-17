package bg.smartfridge.web;

import bg.smartfridge.security.AuthUser;
import bg.smartfridge.security.CurrentUser;
import bg.smartfridge.service.FridgeService;
import bg.smartfridge.service.FridgeViewService;
import bg.smartfridge.service.OrderFlow;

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

/** Наличности. След всяко вадене се проверяват минимумите. */
@RestController
@RequestMapping("/api/fridge")
public class FridgeController {

    private final CurrentUser currentUser;
    private final FridgeService fridge;
    private final FridgeViewService views;
    private final OrderFlow flow;

    public FridgeController(CurrentUser currentUser, FridgeService fridge, FridgeViewService views,
                            OrderFlow flow) {
        this.currentUser = currentUser;
        this.fridge = fridge;
        this.views = views;
        this.flow = flow;
    }

    @GetMapping
    public List<Views.StockView> stock() {
        return views.stock(currentUser.get().householdId());
    }

    @GetMapping("/events")
    public List<Views.EventView> events() {
        return views.events(currentUser.get().householdId());
    }

    @PostMapping("/add")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(@Valid @RequestBody Requests.AddToFridge request) {
        fridge.add(currentUser.get(), request.productId(), request.quantity(), request.brand(), request.expiresOn());
    }

    @PostMapping("/consume")
    public Views.FridgeChange consume(@Valid @RequestBody Requests.Consume request) {
        AuthUser user = currentUser.get();
        fridge.consume(user, request.productId(), request.quantity(), request.thrownAway(), request.note());
        return new Views.FridgeChange(flow.checkStock(user.householdId()));
    }

    @PutMapping("/items/{id}")
    public Views.FridgeChange correct(@PathVariable Long id, @Valid @RequestBody Requests.CorrectBatch request) {
        AuthUser user = currentUser.get();
        fridge.correct(user, id, request.quantity(), request.expiresOn());
        return new Views.FridgeChange(flow.checkStock(user.householdId()));
    }
}
