package bg.smartfridge.security;

import bg.smartfridge.domain.Role;
import bg.smartfridge.service.BusinessException;

import org.springframework.http.HttpStatus;

/** Влезлият потребител, какъвто е записан в токена. */
public record AuthUser(Long id, Long householdId, String name, Role role) {

    /** Плащанията и правилата са само за собственика. */
    public void requireOwner() {
        if (role != Role.OWNER) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Само собственикът на домакинството може да прави това.");
        }
    }
}
