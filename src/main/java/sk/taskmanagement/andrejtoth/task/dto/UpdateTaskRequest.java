package sk.taskmanagement.andrejtoth.task.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Vstup pre {@code PUT /api/tasks/{id}} — mení len obsah úlohy (title, description). Status
 * a vlastník majú vlastné {@code PATCH} endpointy ({@link ChangeStatusRequest},
 * {@link ReassignTaskRequest}) — dôvod, prečo nie sú súčasťou plného {@code PUT}, je v tele
 * commitu, ktorý ich zavádza.
 */
public record UpdateTaskRequest(

        @NotBlank
        @Size(max = 200)
        String title,

        @Size(max = 2000)
        String description
) {
}
