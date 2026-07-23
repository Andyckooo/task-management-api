package sk.taskmanagement.andrejtoth.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import sk.taskmanagement.andrejtoth.common.error.ErrorResponse;
import tools.jackson.databind.ObjectMapper;

/**
 * Priame volanie handlerov, ktoré Spring Security používa <b>mimo</b> {@code DispatcherServlet}.
 *
 * <p>Prečo unit test a nie integračný: {@code SecurityConfig} má v {@code authorizeHttpRequests}
 * len {@code permitAll()} a {@code authenticated()}, takže autentifikovaný request na úrovni
 * {@code AuthorizationFilter} nikdy nezamietne — {@link RestAccessDeniedHandler} je pri dnešnej
 * konfigurácii z HTTP nedosiahnuteľný. (Všetky 403 v integračných testoch vznikajú vnútri
 * servletu: buď v service vrstve, alebo z {@code @PreAuthorize}, a rieši ich
 * {@code GlobalExceptionHandler}.) Handler je napriek tomu správna poistka pre okamih, keď do
 * konfigurácie pribudne rolové pravidlo — a musí byť pokrytý, inak by sa jeho odstránenie
 * nedalo odhaliť žiadnym testom.
 */
class SecurityErrorHandlerTest {

    private static final List<String> ERROR_RESPONSE_FIELDS = Arrays.stream(ErrorResponse.class.getRecordComponents())
            .map(RecordComponent::getName)
            .toList();

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void entryPointWritesUnauthorizedErrorResponse() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/tasks");
        MockHttpServletResponse response = new MockHttpServletResponse();

        new RestAuthenticationEntryPoint(objectMapper)
                .commence(request, response, new InsufficientAuthenticationException("no token"));

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getContentType()).isEqualTo("application/json");
        assertThat(bodyFieldsOf(response)).isEqualTo(ERROR_RESPONSE_FIELDS);
        assertThat(fieldValue(response, "path")).isEqualTo("/api/tasks");
    }

    @Test
    void accessDeniedHandlerWritesForbiddenErrorResponse() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/users");
        MockHttpServletResponse response = new MockHttpServletResponse();

        new RestAccessDeniedHandler(objectMapper)
                .handle(request, response, new AccessDeniedException("denied"));

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentType()).isEqualTo("application/json");
        assertThat(bodyFieldsOf(response)).isEqualTo(ERROR_RESPONSE_FIELDS);
        assertThat(fieldValue(response, "path")).isEqualTo("/api/users");
    }

    /**
     * Detail výnimky sa nesmie dostať ku klientovi ani odtiaľto — hláška je konštanta, nie
     * {@code exception.getMessage()}. Inak by 401/403 prezrádzalo vnútornosti Spring Security.
     */
    @Test
    void handlersNeverLeakExceptionDetails() throws Exception {
        MockHttpServletResponse unauthorized = new MockHttpServletResponse();
        new RestAuthenticationEntryPoint(objectMapper).commence(
                new MockHttpServletRequest("GET", "/api/tasks"),
                unauthorized,
                new InsufficientAuthenticationException("token expired at 12:00 for user@example.test"));

        MockHttpServletResponse forbidden = new MockHttpServletResponse();
        new RestAccessDeniedHandler(objectMapper).handle(
                new MockHttpServletRequest("GET", "/api/users"),
                forbidden,
                new AccessDeniedException("missing authority ROLE_ADMIN"));

        assertThat(unauthorized.getContentAsString()).doesNotContain("user@example.test", "12:00");
        assertThat(forbidden.getContentAsString()).doesNotContain("ROLE_ADMIN");
    }

    private List<String> bodyFieldsOf(MockHttpServletResponse response) throws Exception {
        return List.copyOf(objectMapper.readTree(response.getContentAsString()).propertyNames());
    }

    private String fieldValue(MockHttpServletResponse response, String field) throws Exception {
        return objectMapper.readTree(response.getContentAsString()).get(field).asString();
    }
}
