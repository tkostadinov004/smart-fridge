package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.order.OrderSummaryDTO;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.order.InvalidOrderStateException;
import bg.sofia.uni.fmi.smartfridge.exception.order.OrderNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Service contract for reading and changing orders.
 */
public interface OrderService {
    /**
     * Returns all orders of the household, newest first.
     *
     * @param householdId the id of the household
     * @return a list of {@link OrderSummaryDTO}
     */
    List<OrderSummaryDTO> list(UUID householdId);

    /**
     * Returns an order with its lines, rule checks and payments.
     *
     * @param householdId the id of the household
     * @param orderId     the id of the order
     * @return {@link OrderDetailsDTO}
     * @throws OrderNotFoundException if the order does not belong to the household
     */
    OrderDetailsDTO get(UUID householdId, UUID orderId);

    /**
     * Changes the packs of a pending order and runs the rule checks again. Lines with 0 packs are removed.
     *
     * @param user    the logged-in user
     * @param orderId the id of the order
     * @param packs   packs by order line id
     * @throws NotHouseholdOwnerException if the user is not the owner
     * @throws OrderNotFoundException     if the order does not belong to the household
     * @throws InvalidOrderStateException if the order has already been paid
     * @throws InvalidRequestException    if the order becomes empty or falls below the merchant minimum
     */
    void edit(AuthUser user, UUID orderId, Map<UUID, Integer> packs);
}
