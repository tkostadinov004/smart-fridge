package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserLoginDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserRegisterDTO;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.response.AuthResponse;
import bg.sofia.uni.fmi.smartfridge.service.contract.AccountService;
import bg.sofia.uni.fmi.smartfridge.utils.JwtUtils;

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
