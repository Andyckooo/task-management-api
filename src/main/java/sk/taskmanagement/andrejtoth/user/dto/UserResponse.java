package sk.taskmanagement.andrejtoth.user.dto;

import sk.taskmanagement.andrejtoth.user.Role;

/**
 * Odpoveď nad entitou {@code User} pre CRUD endpointy vo fáze 4 — zámerne bez hesla
 * (bezpečnostné pravidlo 2).
 *
 * <p>Tvarom je zhodná s {@code auth.dto.RegisterResponse}, ale ide o samostatný typ.
 * {@code RegisterResponse} patrí doméne {@code auth} a vznikla skôr, než tento typ existoval
 * (viď jej javadoc) — netreba ich preto spätne zlučovať.
 */
public record UserResponse(
        Long id,
        String firstName,
        String surname,
        String email,
        Role role
) {
}
