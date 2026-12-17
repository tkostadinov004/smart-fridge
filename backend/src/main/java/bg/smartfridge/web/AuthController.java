package bg.smartfridge.web;

import bg.smartfridge.security.AuthUser;
import bg.smartfridge.security.TokenService;
import bg.smartfridge.service.AccountService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Регистрация и вход. Единствените адреси без токен. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AccountService accounts;
    private final TokenService tokens;

    public AuthController(AccountService accounts, TokenService tokens) {
        this.accounts = accounts;
        this.tokens = tokens;
    }

    @PostMapping("/register")
    public Views.Session register(@Valid @RequestBody Requests.Register request) {
        return session(accounts.register(request));
    }

    @PostMapping("/login")
    public Views.Session login(@Valid @RequestBody Requests.Login request) {
        return session(accounts.login(request));
    }

    private Views.Session session(AuthUser user) {
        return new Views.Session(tokens.issue(user), accounts.me(user));
    }
}
