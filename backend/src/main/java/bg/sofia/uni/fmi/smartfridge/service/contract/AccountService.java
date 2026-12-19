package bg.sofia.uni.fmi.smartfridge.service.contract;

import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserLoginDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserRegisterDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.household.UpdateHouseholdDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.UserDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.household.HouseholdDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.InvalidRequestException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.AccountNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.WrongCredentialsException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.WrongPasswordException;
import bg.sofia.uni.fmi.smartfridge.exception.household.InvalidInviteCodeException;
import bg.sofia.uni.fmi.smartfridge.exception.user.UserAlreadyExistsException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;

/**
 * Service contract for accounts and households.
 */
public interface AccountService {
    /**
     * Creates an account. Without an invite code a new household is created, with its default policy and an
     * empty wallet, and the user becomes its owner. With an invite code the user joins that household as a member.
     *
     * @param dto the {@link UserRegisterDTO} containing the registration data
     * @return the {@link AuthUser} of the new account
     * @throws UserAlreadyExistsException  if an account with the same email exists
     * @throws InvalidInviteCodeException  if no household has the given invite code
     * @throws InvalidRequestException     if a new household is created without a name or an address
     */
    AuthUser register(UserRegisterDTO dto);

    /**
     * Checks the credentials of a user.
     *
     * @param dto the {@link UserLoginDTO} containing the email and the password
     * @return the {@link AuthUser} of the account
     * @throws WrongCredentialsException if the email or the password is wrong
     */
    AuthUser login(UserLoginDTO dto);

    /**
     * Returns the details of the logged-in user.
     *
     * @param user the logged-in user
     * @return {@link UserDetailsDTO}
     * @throws AccountNotFoundException if the account no longer exists
     */
    UserDetailsDTO me(AuthUser user);

    /**
     * Returns the household of the user and its members. The invite code is only returned to the owner.
     *
     * @param user the logged-in user
     * @return {@link HouseholdDetailsDTO}
     */
    HouseholdDetailsDTO household(AuthUser user);

    /**
     * Changes the name and the delivery address of the household.
     *
     * @param user the logged-in user
     * @param dto  the {@link UpdateHouseholdDTO} containing the new data and the password of the user
     * @throws NotHouseholdOwnerException if the user is not the owner
     * @throws WrongPasswordException     if the password is wrong
     */
    void updateHousehold(AuthUser user, UpdateHouseholdDTO dto);
}
