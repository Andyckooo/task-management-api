package sk.taskmanagement.andrejtoth.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import sk.taskmanagement.andrejtoth.auth.dto.LoginRequest;
import sk.taskmanagement.andrejtoth.auth.dto.LoginResponse;
import sk.taskmanagement.andrejtoth.auth.dto.RegisterRequest;
import sk.taskmanagement.andrejtoth.auth.dto.RegisterResponse;
import sk.taskmanagement.andrejtoth.common.error.ErrorResponse;

/**
 * Verejné auth endpointy — {@code /api/auth/**} je jediná oblasť API bez vyžadovaného tokenu
 * (viď {@code SecurityConfig}). Preto na tomto controlleri zámerne nie je
 * {@code @SecurityRequirement} — v Swagger UI zostávajú tieto endpointy bez zámku.
 */
@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Registrácia a prihlásenie — verejné, bez tokenu")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @Operation(
            summary = "Registrácia nového používateľa",
            description = "Vytvorí účet vždy s rolou USER — registráciou sa nedá získať ADMIN."
    )
    @ApiResponse(responseCode = "201", description = "Používateľ vytvorený")
    @ApiResponse(responseCode = "409", description = "Email už existuje",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public RegisterResponse register(@Valid @RequestBody RegisterRequest request) {
        return authService.register(request);
    }

    @Operation(
            summary = "Prihlásenie a vydanie JWT tokenu",
            description = "Nesprávne údaje vracajú 401 s rovnakou hláškou pre neexistujúci email "
                    + "aj zlé heslo — API neprezrádza, ktoré emaily sú registrované."
    )
    @ApiResponse(responseCode = "200", description = "Token vydaný")
    @ApiResponse(responseCode = "401", description = "Nesprávne prihlasovacie údaje",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }
}
