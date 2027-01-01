package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.dto.input.policy.ChangePaymentDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.SavePolicyDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.policy.SaveStockRuleDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.policy.PolicyDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.WrongPasswordException;
import bg.sofia.uni.fmi.smartfridge.exception.payment.InvalidCardException;
import bg.sofia.uni.fmi.smartfridge.exception.policy.PolicyNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.product.ProductNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Service contract for the household's rules, payment method and refill rules.
 */
public interface PolicyService {
    /**
     * Returns the policy of the household together with all merchants.
     *
     * @param householdId the id of the household
     * @return {@link PolicyDetailsDTO}
     * @throws PolicyNotFoundException if the household has no policy
     */
    PolicyDetailsDTO get(UUID householdId);

    /**
     * Saves the spending and autonomy rules.
     *
     * @param user the logged-in user
     * @param dto  the {@link SavePolicyDTO} containing the rules and the password of the user
     * @throws NotHouseholdOwnerException if the user is not the owner
     * @throws WrongPasswordException     if the password is wrong
     * @throws InvalidRequestException    if a merchant is unknown
     */
    void save(AuthUser user, SavePolicyDTO dto);

    /**
     * Changes the payment method.
     *
     * @param user the logged-in user
     * @param dto  the {@link ChangePaymentDTO} containing the method, the card and the password of the user
     * @throws NotHouseholdOwnerException if the user is not the owner
     * @throws WrongPasswordException     if the password is wrong
     * @throws InvalidCardException       if the card is unknown
     */
    void changePayment(AuthUser user, ChangePaymentDTO dto);

    /**
     * Gives consent for automatic payments within the rules.
     *
     * @param user     the logged-in user
     * @param password the password of the user
     * @throws NotHouseholdOwnerException if the user is not the owner
     * @throws WrongPasswordException     if the password is wrong
     */
    void giveMandate(AuthUser user, String password);

    /**
     * Withdraws the consent for automatic payments. Scheduled orders then wait for approval.
     *
     * @param user the logged-in user
     * @throws NotHouseholdOwnerException if the user is not the owner
     */
    void stopPayments(AuthUser user);

    /**
     * Stops automatic orders until a date, inclusive.
     *
     * @param user  the logged-in user
     * @param until the last day of the vacation, or {@code null} to turn vacation mode off
     * @throws NotHouseholdOwnerException if the user is not the owner
     * @throws InvalidRequestException    if the date is in the past
     */
    void setVacation(AuthUser user, LocalDate until);

    /**
     * Creates or changes the refill rule of a product.
     *
     * @param user      the logged-in user
     * @param productId the id of the product
     * @param dto       the {@link SaveStockRuleDTO} containing the rule
     * @throws NotHouseholdOwnerException if the user is not the owner
     * @throws ProductNotFoundException   if the product is not visible to the household
     * @throws InvalidRequestException    if the refill amount does not fit the refill mode
     */
    void saveRule(AuthUser user, UUID productId, SaveStockRuleDTO dto);
}
