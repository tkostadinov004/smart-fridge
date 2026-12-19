package bg.smartfridge.model.auth;

import bg.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.smartfridge.utils.messages.ExceptionMessages;

public record AuthUser(Long id, Long householdId, String name, Role role) {

    public void requireOwner() {
        if (role != Role.OWNER) {
            throw new NotHouseholdOwnerException(ExceptionMessages.Auth.ownerOnly());
        }
    }
}
