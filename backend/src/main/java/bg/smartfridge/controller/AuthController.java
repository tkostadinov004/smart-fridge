package bg.smartfridge.controller;

import bg.smartfridge.dto.input.auth.UserLoginDTO;
import bg.smartfridge.dto.input.auth.UserRegisterDTO;
import bg.smartfridge.model.auth.AuthUser;
import bg.smartfridge.response.AuthResponse;
import bg.smartfridge.service.contract.AccountService;
import bg.smartfridge.utils.JwtUtils;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AccountService accounts;
    private final JwtUtils tokens;

    public AuthController(AccountService accounts, JwtUtils tokens) {
        this.accounts = accounts;
        this.tokens = tokens;
    }

    @PostMapping("/register")
    public AuthResponse register(@Valid @RequestBody UserRegisterDTO request) {
        return session(accounts.register(request));
    }

    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody UserLoginDTO request) {
        return session(accounts.login(request));
    }

    private AuthResponse session(AuthUser user) {
        return new AuthResponse(tokens.issue(user), accounts.me(user));
    }
}
