package bg.smartfridge.controller.common;

import bg.smartfridge.model.auth.AuthUser;
import bg.smartfridge.model.auth.Role;

import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

@Component
public class CurrentUser {

    public AuthUser get() {
        Jwt jwt = (Jwt) SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        return new AuthUser(Long.valueOf(jwt.getSubject()), Long.valueOf(jwt.getClaimAsString("household")),
                jwt.getClaimAsString("name"), Role.valueOf(jwt.getClaimAsString("role")));
    }
}
