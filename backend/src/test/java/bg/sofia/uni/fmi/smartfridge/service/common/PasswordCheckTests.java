package bg.sofia.uni.fmi.smartfridge.service.common;

import bg.sofia.uni.fmi.smartfridge.exception.auth.WrongPasswordException;
import bg.sofia.uni.fmi.smartfridge.model.AppUser;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;
import bg.sofia.uni.fmi.smartfridge.repository.AppUserRepository;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.PASSWORD;
import static bg.sofia.uni.fmi.smartfridge.TestData.appUser;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class PasswordCheckTests {
    private static final AppUser USER = appUser(OWNER.id(), OWNER.name(), "owner@mail.bg", Role.OWNER);

    @Mock
    private AppUserRepository users;
    @Mock
    private PasswordEncoder encoder;

    @InjectMocks
    private PasswordCheck passwordCheck;

    @Test
    void testConfirm_ThrowsOnWrongPassword() {
        when(users.findById(OWNER.id())).thenReturn(Optional.of(USER));
        when(encoder.matches("wrong", USER.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> passwordCheck.confirm(OWNER, "wrong"))
                .hasMessage(ExceptionMessages.Auth.wrongPassword())
                .isExactlyInstanceOf(WrongPasswordException.class);
    }

    @Test
    void testConfirm_AcceptsCorrectPassword() {
        when(users.findById(OWNER.id())).thenReturn(Optional.of(USER));
        when(encoder.matches(PASSWORD, USER.getPasswordHash())).thenReturn(true);

        assertThatCode(() -> passwordCheck.confirm(OWNER, PASSWORD)).doesNotThrowAnyException();

        verify(encoder, times(1)).matches(PASSWORD, USER.getPasswordHash());
    }
}
