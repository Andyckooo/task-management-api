package sk.taskmanagement.andrejtoth.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import sk.taskmanagement.andrejtoth.common.error.ErrorResponse;
import tools.jackson.databind.ObjectMapper;

/**
 * Spoločné skladanie a serializácia {@link ErrorResponse} pre
 * {@link RestAuthenticationEntryPoint} a {@link RestAccessDeniedHandler} — oba bežia mimo
 * {@code DispatcherServlet}, takže nemôžu použiť súkromný {@code build(...)} v
 * {@code GlobalExceptionHandler}, ale medzi sebou duplicitu mať nemusia.
 */
final class SecurityErrorResponseWriter {

    private SecurityErrorResponseWriter() {
    }

    static void write(
            HttpServletResponse response,
            ObjectMapper objectMapper,
            HttpStatus status,
            String message,
            String path
    ) throws IOException {
        ErrorResponse body = new ErrorResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                message,
                path,
                List.of()
        );

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
