package sk.taskmanagement.andrejtoth.task;

import jakarta.persistence.criteria.JoinType;
import org.springframework.data.jpa.domain.Specification;

/**
 * Stavebné bloky pre {@code Specification<Task>} použité vo výpise úloh — {@code TaskService}
 * ich skladá podľa toho, čo request skutočne obsahuje (viď javadoc {@link TaskRepository}).
 */
final class TaskSpecifications {

    private TaskSpecifications() {
    }

    static Specification<Task> hasOwner(Long ownerId) {
        return (root, query, cb) -> cb.equal(root.get("owner").get("id"), ownerId);
    }

    static Specification<Task> hasStatus(TaskStatus status) {
        return (root, query, cb) -> cb.equal(root.get("status"), status);
    }

    static Specification<Task> titleContains(String title) {
        return (root, query, cb) -> cb.like(cb.lower(root.get("title")), "%" + title.toLowerCase() + "%");
    }

    /**
     * Explicitný {@code JOIN FETCH} vlastníka. {@code Task.owner} je LAZY (viď javadoc
     * {@link Task}), takže bez tohto by stránkovaný výpis spustil samostatný SELECT pre
     * vlastníka každej úlohy (N+1) — {@code TaskResponse} totiž vlastníka potrebuje vždy.
     * Podmienka na typ výsledku vynecháva fetch pri COUNT dopyte, ktorý si Spring Data pýta
     * pre výpočet {@code totalElements} — tam by bol jednak zbytočný, jednak s agregáciou
     * v Hibernate nefunguje.
     */
    static Specification<Task> fetchOwner() {
        return (root, query, cb) -> {
            if (query.getResultType() != Long.class) {
                root.fetch("owner", JoinType.LEFT);
            }
            return cb.conjunction();
        };
    }
}
