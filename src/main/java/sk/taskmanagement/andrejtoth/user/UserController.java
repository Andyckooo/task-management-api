package sk.taskmanagement.andrejtoth.user;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import sk.taskmanagement.andrejtoth.common.error.ErrorResponse;
import sk.taskmanagement.andrejtoth.user.dto.UpdateUserRequest;
import sk.taskmanagement.andrejtoth.user.dto.UserResponse;

/**
 * CRUD nad používateľmi. Všetky endpointy vyžadujú platný token — {@code /api/users/**} nie
 * je v {@code SecurityConfig} vo výnimke {@code permitAll()}.
 *
 * <p>{@code Authentication} sem Spring vloží automaticky z bezpečnostného kontextu naplneného
 * {@code JwtAuthenticationFilter}; controller z neho berie len email volajúceho
 * ({@code getName()}) a posiela ho do {@code UserService} — samotné rozhodnutie, či volajúci
 * smie k dátam pristúpiť, robí výhradne service vrstva.
 */
@RestController
@RequestMapping("/api/users")
@Tag(name = "Users", description = "Správa používateľov — ADMIN nad všetkými, USER len nad sebou")
@SecurityRequirement(name = "bearerAuth")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Zoznam všetkých používateľov je vyhradený pre ADMIN. Tu stačí kontrola roly, takže ju
     * rieši {@code @PreAuthorize} priamo na controlleri (bezpečnostné pravidlo 5) — na rozdiel
     * od endpointov nižšie, kde je potrebná aj kontrola vlastníctva v service vrstve.
     */
    @Operation(summary = "Zoznam všetkých používateľov", description = "Len pre ADMIN.")
    @ApiResponse(responseCode = "200", description = "Zoznam používateľov")
    @ApiResponse(responseCode = "403", description = "Nedostatočné oprávnenie (nie ADMIN)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserResponse> findAll() {
        return userService.findAll();
    }

    @Operation(summary = "Detail používateľa", description = "USER vidí len seba, ADMIN kohokoľvek.")
    @ApiResponse(responseCode = "200", description = "Nájdený používateľ")
    @ApiResponse(responseCode = "403", description = "Prístup k cudziemu používateľovi",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Používateľ neexistuje",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/{id}")
    public UserResponse findById(@PathVariable Long id, Authentication authentication) {
        return userService.findById(id, authentication.getName());
    }

    @Operation(
            summary = "Úprava používateľa",
            description = "USER môže meniť len seba a nesmie si zmeniť rolu; rolu mení len ADMIN. "
                    + "Prázdne heslo ponechá pôvodné."
    )
    @ApiResponse(responseCode = "200", description = "Používateľ upravený")
    @ApiResponse(responseCode = "403", description = "Úprava cudzieho účtu alebo eskalácia roly",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Používateľ neexistuje",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Email už používa iný účet",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping("/{id}")
    public UserResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request,
            Authentication authentication
    ) {
        return userService.update(id, request, authentication.getName());
    }

    @Operation(
            summary = "Zmazanie používateľa",
            description = "USER môže zmazať len seba. Používateľa, ktorý vlastní úlohy, nemožno "
                    + "zmazať (409) — úlohy treba najprv preradiť."
    )
    @ApiResponse(responseCode = "204", description = "Používateľ zmazaný")
    @ApiResponse(responseCode = "403", description = "Zmazanie cudzieho účtu",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Používateľ neexistuje",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "409", description = "Používateľ vlastní úlohy",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication authentication) {
        userService.delete(id, authentication.getName());
    }
}
