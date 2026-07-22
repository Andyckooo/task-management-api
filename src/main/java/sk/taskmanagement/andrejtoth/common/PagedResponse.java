package sk.taskmanagement.andrejtoth.common;

import java.util.List;
import org.springframework.data.domain.Page;

/**
 * Vlastný obal nad stránkovaným výsledkom namiesto surového {@code Page<T>} (R5). {@code Page}
 * zo Spring Data nesie vo svojej JSON reprezentácii aj interné polia ako {@code pageable} či
 * {@code sort}, ktorých tvar sa môže meniť s verziou knižnice. Tento typ je stabilné API, ktoré
 * si projekt riadi sám.
 */
public record PagedResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {

    public static <T> PagedResponse<T> from(Page<T> page) {
        return new PagedResponse<>(
                page.getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages()
        );
    }
}
