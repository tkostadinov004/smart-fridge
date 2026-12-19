package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserLoginDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserRegisterDTO;
import bg.sofia.uni.fmi.smartfridge.dto.output.UserDetailsDTO;
import bg.sofia.uni.fmi.smartfridge.exception.auth.WrongCredentialsException;
import bg.sofia.uni.fmi.smartfridge.exception.household.InvalidInviteCodeException;
import bg.sofia.uni.fmi.smartfridge.exception.user.UserAlreadyExistsException;
import bg.sofia.uni.fmi.smartfridge.model.auth.Role;
import bg.sofia.uni.fmi.smartfridge.service.contract.AccountService;
import bg.sofia.uni.fmi.smartfridge.utils.JwtUtils;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ExceptionMessages;
import bg.sofia.uni.fmi.smartfridge.utils.messages.ValidationConstants;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static bg.sofia.uni.fmi.smartfridge.TestData.OWNER;
import static bg.sofia.uni.fmi.smartfridge.TestData.PASSWORD;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {AuthController.class})
public class AuthControllerTests extends BaseControllerTests {
    private static final String TOKEN = "issued-token";
    private static final String EMAIL = "owner@mail.com";
    private static final UserRegisterDTO REGISTER_DTO =
            new UserRegisterDTO("Owner", EMAIL, PASSWORD, "Home", "1 Main Street", null, false);
    private static final UserLoginDTO LOGIN_DTO = new UserLoginDTO(EMAIL, PASSWORD);
    private static final UserDetailsDTO ME =
            new UserDetailsDTO(OWNER.id(), OWNER.name(), EMAIL, Role.OWNER, "Home", "1 Main Street");

    @MockitoBean
    private AccountService accountService;

    @MockitoBean
    private JwtUtils jwtUtils;

    @Test
    public void testRegister_ReturnsOkWithToken() throws Exception {
        when(accountService.register(REGISTER_DTO)).thenReturn(OWNER);
        when(jwtUtils.issue(OWNER)).thenReturn(TOKEN);
        when(accountService.me(OWNER)).thenReturn(ME);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(REGISTER_DTO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value(TOKEN))
                .andExpect(jsonPath("$.me.name").value(OWNER.name()))
                .andExpect(jsonPath("$.me.role").value(Role.OWNER.name()));
    }

    @Test
    public void testRegister_ReturnsBadRequestOnInvalidData() throws Exception {
        UserRegisterDTO invalid = new UserRegisterDTO("", "not-an-email", "short", null, null, null, false);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.name").value(ValidationConstants.Auth.BLANK_NAME))
                .andExpect(jsonPath("$.fields.email").value(ValidationConstants.Auth.INVALID_EMAIL))
                .andExpect(jsonPath("$.fields.password").value(ValidationConstants.Auth.LENGTH_PASSWORD));
        verify(accountService, never()).register(any());
    }

    @Test
    public void testRegister_ReturnsBadRequestOnUnreadableBody() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.unreadableRequest()));
    }

    @Test
    public void testRegister_ReturnsConflictWhenUserAlreadyExists() throws Exception {
        when(accountService.register(REGISTER_DTO))
                .thenThrow(new UserAlreadyExistsException(ExceptionMessages.User.userAlreadyExists()));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(REGISTER_DTO)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.User.userAlreadyExists()));
    }

    @Test
    public void testRegister_ReturnsBadRequestOnInvalidInviteCode() throws Exception {
        when(accountService.register(REGISTER_DTO))
                .thenThrow(new InvalidInviteCodeException(ExceptionMessages.Household.invalidInviteCode()));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(REGISTER_DTO)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Household.invalidInviteCode()));
    }

    @Test
    public void testLogin_ReturnsOkWithToken() throws Exception {
        when(accountService.login(LOGIN_DTO)).thenReturn(OWNER);
        when(jwtUtils.issue(OWNER)).thenReturn(TOKEN);
        when(accountService.me(OWNER)).thenReturn(ME);

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(LOGIN_DTO)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value(TOKEN))
                .andExpect(jsonPath("$.me.email").value(EMAIL));
    }

    @Test
    public void testLogin_ReturnsBadRequestOnInvalidData() throws Exception {
        UserLoginDTO invalid = new UserLoginDTO("", "");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.email").value(ValidationConstants.Auth.BLANK_EMAIL))
                .andExpect(jsonPath("$.fields.password").value(ValidationConstants.Auth.BLANK_PASSWORD));
    }

    @Test
    public void testLogin_ReturnsUnauthorizedOnWrongCredentials() throws Exception {
        when(accountService.login(LOGIN_DTO))
                .thenThrow(new WrongCredentialsException(ExceptionMessages.Auth.wrongCredentials()));

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON_VALUE)
                        .content(OBJECT_MAPPER.writeValueAsString(LOGIN_DTO)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(ExceptionMessages.Auth.wrongCredentials()));
    }
}
