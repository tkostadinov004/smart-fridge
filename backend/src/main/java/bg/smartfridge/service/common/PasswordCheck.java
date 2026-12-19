package bg.smartfridge.service.common;

import bg.smartfridge.exception.auth.WrongPasswordException;
import bg.smartfridge.model.auth.AuthUser;
import bg.smartfridge.repository.AppUserRepository;
import bg.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class PasswordCheck {

    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public PasswordCheck(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    public void confirm(AuthUser user, String password) {
        String hash = users.findById(user.id()).orElseThrow().getPasswordHash();
        if (!encoder.matches(password, hash)) {
            throw new WrongPasswordException(ExceptionMessages.Auth.wrongPassword());
        }
    }
}
