package sk.taskmanagement.andrejtoth.common.error;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * Jednotné spracovanie výnimiek z controllerov do {@link ErrorResponse}.
 *
 * <p>Nechytá výnimky z bezpečnostného filter chainu (chýbajúci/expirovaný token, zamietnutý
 * prístup na úrovni filtra) — tie sa hádžu mimo {@code DispatcherServlet} a rieši ich
 * samostatný {@code RestAuthenticationEntryPoint} / {@code RestAccessDeniedHandler}.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFound(ResourceNotFoundException ex, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, ex.getMessage(), request, List.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest request) {
        List<ErrorResponse.ValidationError> validationErrors = ex.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> new ErrorResponse.ValidationError(fieldError.getField(), fieldError.getDefaultMessage()))
                .toList();
        return build(HttpStatus.BAD_REQUEST, "Validation failed", request, validationErrors);
    }

    // Nečitateľné/zle stvárnené telo requestu — typicky neplatná hodnota enumu (napr.
    // role: "SUPERADMIN") alebo zlomený JSON. Bez tohto handlera by to Jackson zhodil ešte
    // pred @Valid a spadlo by to do fallbacku nižšie ako 500, hoci ide o chybu klienta.
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleMalformedRequest(HttpMessageNotReadableException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "Malformed request body", request, List.of());
    }

    // Neplatná hodnota parametra requestu (napr. status=FOO pri výpise úloh, alebo nečíselné
    // {id} v ceste) — Spring ju hodí ako MethodArgumentTypeMismatchException ešte pred vstupom
    // do controllera, mimo @Valid. Bez tohto handlera by spadla do fallbacku nižšie ako 500,
    // hoci ide o chybu klienta.
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, "Invalid value for parameter '" + ex.getName() + "'", request, List.of());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return build(HttpStatus.FORBIDDEN, ex.getMessage(), request, List.of());
    }

    // Login zlyhal (zlé heslo alebo neexistujúci email — DaoAuthenticationProvider ich defaultne
    // nerozlišuje, viď CustomUserDetailsService). Hláška je zámerne generická a nepoužíva
    // ex.getMessage(): bezpečnostné pravidlo 8 vyžaduje rovnakú odpoveď pre oba prípady, a to musí
    // platiť aj keby sa raz zmenilo správanie/hláška zo Security. Toto beží vnútri AuthController
    // (POST /api/auth/login je permitAll), teda v rámci DispatcherServletu — na rozdiel od
    // RestAuthenticationEntryPoint, ktorý rieši chýbajúci/neplatný token na chránených endpointoch.
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, "Invalid email or password", request, List.of());
    }

    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateEmail(DuplicateEmailException ex, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), request, List.of());
    }

    @ExceptionHandler(UserHasTasksException.class)
    public ResponseEntity<ErrorResponse> handleUserHasTasks(UserHasTasksException ex, HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, ex.getMessage(), request, List.of());
    }

    // Poistka pre unique/FK constrainty, ktoré service vrstva nestihla predbežne skontrolovať
    // (napr. race condition medzi existsByEmail a insertom) — bez nej by spadli ako 500.
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolation(DataIntegrityViolationException ex, HttpServletRequest request) {
        log.warn("Data integrity violation on {}", request.getRequestURI(), ex);
        return build(HttpStatus.CONFLICT, "Request conflicts with existing data", request, List.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unhandled exception on {}", request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", request, List.of());
    }

    private ResponseEntity<ErrorResponse> build(
            HttpStatus status,
            String message,
            HttpServletRequest request,
            List<ErrorResponse.ValidationError> validationErrors
    ) {
        ErrorResponse body = new ErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI(),
                validationErrors
        );
        return ResponseEntity.status(status).body(body);
    }
}
