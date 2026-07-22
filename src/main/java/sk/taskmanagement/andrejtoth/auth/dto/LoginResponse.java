package sk.taskmanagement.andrejtoth.auth.dto;

import sk.taskmanagement.andrejtoth.user.Role;

/**
 * @param expiresIn platnosť tokenu v sekundách od vydania (nie absolútny timestamp) —
 *                  klient si z toho vie spočítať, kedy si má vyžiadať nový token.
 */
public record LoginResponse(
        String token,
        long expiresIn,
        Role role
) {
}
