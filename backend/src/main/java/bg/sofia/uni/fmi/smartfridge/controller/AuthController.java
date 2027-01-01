package bg.sofia.uni.fmi.smartfridge.controller;

import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserLoginDTO;
import bg.sofia.uni.fmi.smartfridge.dto.input.auth.UserRegisterDTO;
import bg.sofia.uni.fmi.smartfridge.model.auth.AuthUser;
import bg.sofia.uni.fmi.smartfridge.response.AuthResponse;
import bg.sofia.uni.fmi.smartfridge.response.ErrorResponse;
import bg.sofia.uni.fmi.smartfridge.service.contract.AccountService;
import bg.sofia.uni.fmi.smartfridge.utils.JwtUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth", description = "Endpoints for registration and login")
@SecurityRequirements
public class AuthController {

    private final AccountService accounts;
    private final JwtUtils tokens;

    public AuthController(AccountService accounts, JwtUtils tokens) {
        this.accounts = accounts;
        this.tokens = tokens;
    }

    @Operation(summary = "Register a new user",
            description = "Creates an account, either with a new household or by joining an existing one with an invite code, and returns an access token.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "User registered successfully",
                    content = @Content(schema = @Schema(implementation = AuthResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid user data, missing household details or unknown invite code",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "A user with the provided email already exists",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/register")
    public AuthResponse register(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "User registration data", required = true, content = @Content)
            @Valid @RequestBody UserRegisterDTO request) {
        return session(accounts.register(request));
    }

    @Operation(summary = "Authenticate a user", description = "Validates the credentials and returns an access token.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Successfully authenticated",
                    content = @Content(schema = @Schema(implementation = AuthResponse.class))),
            @ApiResponse(responseCode = "400", description = "Invalid request data",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "401", description = "Wrong email or password",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "500", description = "Unexpected server error",
                    content = @Content)
    })
    @PostMapping("/login")
    public AuthResponse login(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(description = "User credentials", required = true, content = @Content)
            @Valid @RequestBody UserLoginDTO request) {
        return session(accounts.login(request));
    }

    private AuthResponse session(AuthUser user) {
        return new AuthResponse(tokens.issue(user), accounts.me(user));
    }
}
