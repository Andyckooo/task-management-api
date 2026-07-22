package sk.taskmanagement.andrejtoth.user;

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
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public List<UserResponse> findAll() {
        return userService.findAll();
    }

    @GetMapping("/{id}")
    public UserResponse findById(@PathVariable Long id, Authentication authentication) {
        return userService.findById(id, authentication.getName());
    }

    @PutMapping("/{id}")
    public UserResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateUserRequest request,
            Authentication authentication
    ) {
        return userService.update(id, request, authentication.getName());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication authentication) {
        userService.delete(id, authentication.getName());
    }
}
