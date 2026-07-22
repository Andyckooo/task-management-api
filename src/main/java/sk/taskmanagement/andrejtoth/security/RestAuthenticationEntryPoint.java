package sk.taskmanagement.andrejtoth.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import sk.taskmanagement.andrejtoth.common.error.ErrorResponse;
import tools.jackson.databind.ObjectMapper;

/**
 * 401 pre requesty bez platnej autentifikácie na chránenom endpointe.
 *
 * <p>Toto beží mimo {@code DispatcherServlet} — {@code GlobalExceptionHandler} (
 * {@code @RestControllerAdvice}) sem nikdy nedostane šancu zasiahnuť, lebo request sa k
 * žiadnemu controlleru vôbec nedostal (viď CLAUDE.md, sekcia „Chybové odpovede"). Preto si
 * telo {@link ErrorResponse} skladá a serializuje ručne cez {@link SecurityErrorResponseWriter},
 * tým istým {@link ObjectMapper}om (Jackson 3, bean {@code jacksonJsonMapper}), akým Spring MVC
 * serializuje odpovede z controllerov — inak by mal klient pre 401 iný tvar JSON-u než pre
 * zvyšok API.
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public RestAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException
    ) throws IOException, ServletException {
        SecurityErrorResponseWriter.write(
                response,
                objectMapper,
                HttpStatus.UNAUTHORIZED,
                "Authentication is required to access this resource",
                request.getRequestURI()
        );
    }
}
