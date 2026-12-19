package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.controller.common.CurrentUser;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.CancelOrderDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.DeliverOrderDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.EditOrderDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.LinePacksDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.order.RefundOrderDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderSummaryDTO;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderExecutionService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderFlowService;
import bg.sofia.uni.fmi.smartfridge.service.contract.OrderService;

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

@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final CurrentUser currentUser;
    private final OrderService orders;
    private final OrderFlowService flow;
    private final OrderExecutionService executor;

    public OrderController(CurrentUser currentUser, OrderService orders, OrderFlowService flow, OrderExecutionService executor) {
        this.currentUser = currentUser;
        this.orders = orders;
        this.flow = flow;
        this.executor = executor;
    }

    @GetMapping
    public List<OrderSummaryDTO> list() {
        return orders.list(currentUser.get().householdId());
    }

    @GetMapping("/{id}")
    public OrderDetailsDTO get(@PathVariable Long id) {
        return orders.get(currentUser.get().householdId(), id);
    }

    @PutMapping("/{id}")
    public OrderDetailsDTO edit(@PathVariable Long id, @Valid @RequestBody EditOrderDTO request) {
        orders.edit(currentUser.get(), id, packs(request.lines()));
        return get(id);
    }

    @PostMapping("/{id}/approve")
    public OrderDetailsDTO approve(@PathVariable Long id) {
        flow.approve(currentUser.get(), id);
        return get(id);
    }

    @PostMapping("/{id}/cancel")
    public OrderDetailsDTO cancel(@PathVariable Long id, @Valid @RequestBody CancelOrderDTO request) {
        executor.cancel(currentUser.get(), id, request.snoozeDays());
        return get(id);
    }

    @PostMapping("/{id}/deliver")
    public OrderDetailsDTO deliver(@PathVariable Long id, @Valid @RequestBody DeliverOrderDTO request) {
        executor.deliver(currentUser.get(), id, packs(request.lines()));
        return get(id);
    }

    @PostMapping("/{id}/refund")
    public OrderDetailsDTO refund(@PathVariable Long id, @Valid @RequestBody RefundOrderDTO request) {
        executor.refund(currentUser.get(), id, packs(request.lines()), request.reason(), request.requestId());
        return get(id);
    }

    private static Map<Long, Integer> packs(List<LinePacksDTO> lines) {
        return lines.stream().collect(Collectors.toMap(LinePacksDTO::lineId, LinePacksDTO::packs, (a, b) -> b));
    }
}
