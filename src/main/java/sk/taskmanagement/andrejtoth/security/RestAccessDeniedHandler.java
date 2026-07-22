package sk.taskmanagement.andrejtoth.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/**
 * 403 pre autentifikovaný request, ktorému chýba oprávnenie (napr. rola) — na rozdiel od
 * {@link RestAuthenticationEntryPoint} tu {@code Authentication} v kontexte existuje, len
 * nestačí na požadovanú autorizáciu.
 *
 * <p>Rovnaký dôvod na ručnú serializáciu cez {@link SecurityErrorResponseWriter} ako pri entry
 * pointe: beží mimo {@code DispatcherServlet}, takže {@code GlobalExceptionHandler} (ktorý
 * pokrýva {@code AccessDeniedException} hodenú až vnútri controllera/service vrstvy) toto
 * nikdy neuvidí.
 */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final ObjectMapper objectMapper;

    public RestAccessDeniedHandler(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void handle(
            HttpServletRequest request,
            HttpServletResponse response,
            AccessDeniedException accessDeniedException
    ) throws IOException, ServletException {
        SecurityErrorResponseWriter.write(
                response,
                objectMapper,
                HttpStatus.FORBIDDEN,
                "You do not have permission to access this resource",
                request.getRequestURI()
        );
    }
}
