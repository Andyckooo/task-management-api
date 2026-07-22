package sk.taskmanagement.andrejtoth.task.dto;

/**
 * Zredukovaný pohľad na vlastníka úlohy vnorený v {@link TaskResponse} — zámerne bez emailu
 * a role. Task response identifikuje vlastníka, nepotrebuje jeho kontaktné ani administratívne
 * údaje; tie patria do {@code UserResponse} (fáza 4), ktorý sa pýta priamo cez
 * {@code /api/users/{id}}.
 */
public record UserSummary(
        Long id,
        String firstName,
        String surname
) {
}
