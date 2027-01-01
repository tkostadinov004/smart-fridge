package bg.sofia.uni.fmi.smartfridge.controller.common;

import bg.sofia.uni.fmi.smartfridge.exception.auth.AccountNotFoundException;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class CurrentUser {

    public AuthUser get() {
        Jwt jwt = (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return new AuthUser(id(jwt.getSubject()), id(jwt.getClaimAsString("household")),
                jwt.getClaimAsString("name"), Role.valueOf(jwt.getClaimAsString("role")));
    }

    /** Tokens issued before the ids became UUIDs are still signed correctly, but no longer point to an account. */
    private static UUID id(String text) {
        try {
            return UUID.fromString(text);
        } catch (IllegalArgumentException e) {
            throw new AccountNotFoundException(ExceptionMessages.Auth.sessionExpired(), e);
        }
    }
}
