package sk.taskmanagement.andrejtoth.task.dto;

import jakarta.validation.constraints.NotNull;
import sk.taskmanagement.andrejtoth.task.TaskStatus;

/**
 * Vstup pre {@code PATCH /api/tasks/{id}/status}. Smie ho poslať vlastník úlohy aj ADMIN.
 */
public record ChangeStatusRequest(

        @NotNull
        TaskStatus status
) {
}
