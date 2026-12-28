package bg.sofia.uni.fmi.smartfridge.service.common;

import bg.sofia.uni.fmi.smartfridge.exception.auth.AccountNotFoundException;
import bg.sofia.uni.fmi.smartfridge.exception.auth.WrongPasswordException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.repository.AppUserRepository;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Asks for the password again before sensitive changes.
 */
@Component
public class PasswordCheck {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public PasswordCheck(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    /**
     * Checks that a password belongs to the user.
     *
     * @param user     the logged-in user
     * @param password the password to check
     * @throws WrongPasswordException if the password is wrong
     */
    public void confirm(AuthUser user, String password) {
        String hash = users.findById(user.id())
            .orElseThrow(() -> new AccountNotFoundException(ExceptionMessages.Auth.accountNotFound()))
            .getPasswordHash();
        if (!encoder.matches(password, hash)) {
            throw new WrongPasswordException(ExceptionMessages.Auth.wrongPassword());
        }
    }
}
