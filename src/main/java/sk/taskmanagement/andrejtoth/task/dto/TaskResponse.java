package sk.taskmanagement.andrejtoth.task.dto;

import java.time.Instant;
import sk.taskmanagement.andrejtoth.task.TaskStatus;

/**
 * Odpoveď nad entitou {@code Task}. Vlastník je vnorený {@link UserSummary}, nie celý
 * {@code UserResponse} — task response nemá dôvod niesť napr. email či rolu vlastníka.
 */
public record TaskResponse(
        Long id,
        String title,
        String description,
        TaskStatus status,
        Instant createdAt,
        Instant updatedAt,
        UserSummary owner
) {
}
