package bg.smartfridge.web;

import bg.smartfridge.security.CurrentUser;
import bg.smartfridge.service.OrderExecutor;
import bg.smartfridge.service.OrderFlow;
import bg.smartfridge.service.OrderService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Поръчки: преглед, промяна, одобрение, доставка, връщане. */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final CurrentUser currentUser;
    private final OrderService orders;
    private final OrderFlow flow;
    private final OrderExecutor executor;

    public OrderController(CurrentUser currentUser, OrderService orders, OrderFlow flow, OrderExecutor executor) {
        this.currentUser = currentUser;
        this.orders = orders;
        this.flow = flow;
        this.executor = executor;
    }

    @GetMapping
    public List<Views.OrderSummary> list() {
        return orders.list(currentUser.get().householdId());
    }

    @GetMapping("/{id}")
    public Views.OrderView get(@PathVariable Long id) {
        return orders.get(currentUser.get().householdId(), id);
    }

    @PutMapping("/{id}")
    public Views.OrderView edit(@PathVariable Long id, @Valid @RequestBody Requests.EditOrder request) {
        orders.edit(currentUser.get(), id, packs(request.lines()));
        return get(id);
    }

    @PostMapping("/{id}/approve")
    public Views.OrderView approve(@PathVariable Long id) {
        flow.approve(currentUser.get(), id);
        return get(id);
    }

    @PostMapping("/{id}/cancel")
    public Views.OrderView cancel(@PathVariable Long id, @Valid @RequestBody Requests.CancelOrder request) {
        executor.cancel(currentUser.get(), id, request.snoozeDays());
        return get(id);
    }

    @PostMapping("/{id}/deliver")
    public Views.OrderView deliver(@PathVariable Long id, @Valid @RequestBody Requests.Deliver request) {
        executor.deliver(currentUser.get(), id, packs(request.lines()));
        return get(id);
    }

    @PostMapping("/{id}/refund")
    public Views.OrderView refund(@PathVariable Long id, @Valid @RequestBody Requests.Refund request) {
        executor.refund(currentUser.get(), id, packs(request.lines()), request.reason(), request.requestId());
        return get(id);
    }

    private static Map<Long, Integer> packs(List<Requests.LinePacks> lines) {
        return lines.stream().collect(Collectors.toMap(Requests.LinePacks::lineId, Requests.LinePacks::packs, (a, b) -> b));
    }
}
