package sk.taskmanagement.andrejtoth.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Vstup verejnej registrácie. Zámerne bez poľa {@code role} — rolu vždy priraďuje
 * {@code AuthService} (vždy {@code USER}), klient si ju nesmie zvoliť (bezpečnostné pravidlo 1).
 */
public record RegisterRequest(

        @NotBlank
        String firstName,

        @NotBlank
        String surname,

        @NotBlank
        @Email
        String email,

        @NotBlank
        @Size(min = 8)
        String password
) {
}
