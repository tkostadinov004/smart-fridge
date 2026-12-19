package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.shopping.AddToShoppingListDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.shopping.OrderNowDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.fridge.FridgeChangeDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.shopping.ShoppingListDTO;
import bg.sofia.uni.fmi.smartfridge.service.contract.ReplenishmentService;
import bg.sofia.uni.fmi.smartfridge.service.contract.ShoppingService;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/shopping")
public class ShoppingController {

    private final CurrentUser currentUser;
    private final ShoppingService shopping;
    private final ReplenishmentService replenishment;

    public ShoppingController(CurrentUser currentUser, ShoppingService shopping, ReplenishmentService replenishment) {
        this.currentUser = currentUser;
        this.shopping = shopping;
        this.replenishment = replenishment;
    }

    @GetMapping
    public ShoppingListDTO get() {
        return shopping.get(currentUser.get().householdId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void add(@Valid @RequestBody AddToShoppingListDTO request) {
        shopping.add(currentUser.get(), request.productId(), request.quantity(), request.note());
    }

    @PostMapping("/{id}/accept")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accept(@PathVariable Long id) {
        shopping.accept(currentUser.get(), id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id) {
        shopping.remove(currentUser.get(), id);
    }

    @PostMapping("/order")
    public FridgeChangeDTO order(@Valid @RequestBody OrderNowDTO request) {
        return new FridgeChangeDTO(replenishment.orderNow(currentUser.get(), request.maxTotal()));
    }
}
