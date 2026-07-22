package sk.taskmanagement.andrejtoth.user;

import org.springframework.stereotype.Component;
import sk.taskmanagement.andrejtoth.user.dto.UserResponse;

/**
 * Mapovanie entity {@code User} na {@link UserResponse}. Ručne, bez MapStructu — v projekte
 * nie je zavedený a pre jediné, jednoduché mapovanie by pridal len ďalšiu závislosť.
 */
@Component
public class UserMapper {

    public UserResponse toResponse(User user) {
        return new UserResponse(user.getId(), user.getFirstName(), user.getSurname(), user.getEmail(), user.getRole());
    }
}
