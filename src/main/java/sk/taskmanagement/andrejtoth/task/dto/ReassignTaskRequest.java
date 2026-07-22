package sk.taskmanagement.andrejtoth.task.dto;

import jakarta.validation.constraints.NotNull;

/**
 * Vstup pre {@code PATCH /api/tasks/{id}/owner} — vyhradené pre ADMIN (bezpečnostné pravidlo 4).
 * Neexistujúci {@code ownerId} vracia 404, nie tiché zlyhanie.
 */
public record ReassignTaskRequest(

        @NotNull
        Long ownerId
) {
}
