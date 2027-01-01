package bg.sofia.uni.fmi.smartfridge.model.auth;

import bg.sofia.uni.fmi.smartfridge.exception.auth.NotHouseholdOwnerException;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import java.util.UUID;

public record AuthUser(UUID id, UUID householdId, String name, Role role) {

    public void requireOwner() {
        if (role != Role.OWNER) {
            throw new NotHouseholdOwnerException(ExceptionMessages.Auth.ownerOnly());
        }
    }
}
