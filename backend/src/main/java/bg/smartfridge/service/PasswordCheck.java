package bg.smartfridge.service;

import bg.smartfridge.repo.AppUserRepository;
import bg.smartfridge.security.AuthUser;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Допълнително потвърждение при промяна на лимити, начин на плащане, съгласие или адрес. */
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
            throw new BusinessException(HttpStatus.FORBIDDEN, "Паролата не е вярна. Промяната не е записана.");
        }
    }
}
