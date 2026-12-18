package bg.smartfridge.security;

import bg.smartfridge.domain.Role;
import bg.smartfridge.service.BusinessException;

import org.springframework.http.HttpStatus;

public record AuthUser(Long id, Long householdId, String name, Role role) {

    public void requireOwner() {
        if (role != Role.OWNER) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "Only the household owner can do this.");
        }
    }
}
