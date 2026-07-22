package sk.taskmanagement.andrejtoth.auth.dto;

import sk.taskmanagement.andrejtoth.user.Role;

/**
 * Odpoveď na úspešnú registráciu — bez hesla (bezpečnostné pravidlo 2).
 *
 * <p>Zámerne samostatný typ, nie {@code user.dto.UserResponse}: ten vzniká až vo fáze 4
 * (commit 14) spolu s plným CRUD nad používateľmi. Registrácia je doména {@code auth}, nie
 * {@code user}, a nemá zmysel na neho čakať alebo mu predbiehať tvar.
 */
public record RegisterResponse(
        Long id,
        String firstName,
        String surname,
        String email,
        Role role
) {
}
