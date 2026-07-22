package sk.taskmanagement.andrejtoth.common.error;

import java.time.Instant;
import java.util.List;

/**
 * Jednotný tvar chybovej odpovede pre celé API — vracia ho {@link GlobalExceptionHandler}
 * aj bezpečnostné handlery mimo {@code DispatcherServlet} (401/403 z filter chainu),
 * aby klient nikdy nedostal dva rôzne tvary chyby.
 */
public record ErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        List<ValidationError> validationErrors
) {

    public record ValidationError(String field, String message) {
    }
}
