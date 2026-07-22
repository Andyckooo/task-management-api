package sk.taskmanagement.andrejtoth.task.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Vstup pre {@code POST /api/tasks}. Zámerne bez poľa {@code status} — nová úloha vždy začína
 * ako {@code NEW}, zmenu stavu rieši samostatný endpoint ({@link ChangeStatusRequest}).
 *
 * @param ownerId vlastník úlohy. {@code USER} smie poslať len {@code null} alebo vlastné id —
 *                inak {@code TaskService} vráti 403 (R4). {@code ADMIN} ním môže priradiť úlohu
 *                ľubovoľnému používateľovi; ak pole vynechá, vlastníkom sa stáva on sám.
 */
public record CreateTaskRequest(

        @NotBlank
        @Size(max = 200)
        String title,

        @Size(max = 2000)
        String description,

        Long ownerId
) {
}
