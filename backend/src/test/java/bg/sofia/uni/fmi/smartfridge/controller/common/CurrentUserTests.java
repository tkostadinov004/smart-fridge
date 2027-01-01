package bg.sofia.uni.fmi.smartfridge.controller.common;

import bg.sofia.uni.fmi.smartfridge.exception.auth.AuthException;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

public class CurrentUserTests {

    private final CurrentUser currentUser = new CurrentUser();

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private static void logIn(String userId, String householdId) {
        Jwt jwt = Jwt.withTokenValue("token").header("alg", "HS256").subject(userId).claim("household", householdId)
                .claim("name", OWNER.name()).claim("role", OWNER.role().name()).build();
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(jwt, null));
    }

    @Test
    void testGet_ReadsUserFromToken() {
        logIn(OWNER.id().toString(), OWNER.householdId().toString());

        assertEquals(OWNER, currentUser.get());
    }

    @Test
    void testGet_RejectsTokenWithNumericIds() {
        logIn("1", "10");

        assertThatThrownBy(currentUser::get).isInstanceOf(AuthException.class)
                .hasMessage(ExceptionMessages.Auth.sessionExpired());
    }
}
