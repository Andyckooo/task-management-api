package sk.taskmanagement.andrejtoth.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Map;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.RequestBuilder;
import sk.taskmanagement.andrejtoth.AbstractIntegrationTest;
import tools.jackson.core.type.TypeReference;

/**
 * Regresný test na jednotný tvar chybovej odpovede pre 401 — tú polovicu kontraktu, ktorá sa
 * ľahko rozbije: {@code @RestControllerAdvice} chytá len výnimky z controllerov, kým chýbajúci
 * alebo expirovaný token zamietne Spring Security ešte pred {@code DispatcherServlet}om. Tam
 * {@code GlobalExceptionHandler} nemá ako zasiahnuť a bez {@link RestAuthenticationEntryPoint}
 * by API vracalo dva rôzne tvary chýb — default zo Spring Boot pre 401 a vlastný
 * {@code ErrorResponse} pre zvyšok. Test preto netvrdí len „vráti 401", ale porovnáva množinu
 * polí s chybou, ktorá vznikla v controlleri.
 *
 * <p><b>Čo sem naopak nepatrí: 403 z filter chainu.</b> Všetky 403, ktoré API dnes vie vrátiť,
 * vznikajú <i>vnútri</i> servletu — buď v service vrstve, alebo z {@code @PreAuthorize} — a
 * rieši ich {@code GlobalExceptionHandler}. {@code SecurityConfig} má v
 * {@code authorizeHttpRequests} len {@code permitAll()} a {@code authenticated()}, takže
 * autentifikovaný request na úrovni {@code AuthorizationFilter} nikdy nezamietne a
 * {@code RestAccessDeniedHandler} je z HTTP nedosiahnuteľný. Pokrýva ho preto priamy unit test
 * {@link SecurityErrorHandlerTest} — inak by sa jeho odstránenie nedalo odhaliť.
 */
class SecurityErrorResponseIntegrationTest extends AbstractIntegrationTest {

    private static final String PROTECTED_PATH = "/api/tasks";

    @Test
    void missingTokenIsUnauthorizedWithUnifiedBody() throws Exception {
        mockMvc.perform(get(PROTECTED_PATH))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.path").value(PROTECTED_PATH))
                .andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.validationErrors").isArray());
    }

    @Test
    void malformedTokenIsUnauthorizedWithUnifiedBody() throws Exception {
        mockMvc.perform(get(PROTECTED_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    /**
     * Expirovaný token je vlastný scenár: {@code JwtAuthenticationFilter} ho ticho zahodí, takže
     * request pokračuje neautentifikovaný a 401 vzniká až na {@code AuthorizationFilter}. Bez
     * tohto testu by sa zámena „ticho ignorovať" za „vyhodiť výnimku" (a teda 500) neodhalila.
     */
    @Test
    void expiredTokenIsUnauthorizedWithUnifiedBody() throws Exception {
        mockMvc.perform(get(PROTECTED_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredToken()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value(PROTECTED_PATH));
    }

    /** Token podpísaný iným kľúčom nesmie prejsť — inak by si ho ktokoľvek vyrobil sám. */
    @Test
    void tokenSignedWithForeignKeyIsRejected() throws Exception {
        mockMvc.perform(get(PROTECTED_PATH)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + forgedToken()))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Jadro tohto testu: 401 spred {@code DispatcherServlet}u a 404 z controllera musia mať
     * rovnakú množinu polí. Porovnáva sa tvar, nie hodnoty — tie sa z podstaty líšia.
     */
    @Test
    void errorShapeFromFilterChainMatchesErrorShapeFromController() throws Exception {
        Map<String, Object> fromFilterChain = errorBody(get(PROTECTED_PATH), 401);

        String token = registerAndLogin("shape");
        Map<String, Object> fromController = errorBody(
                get("/api/tasks/{id}", 999_999_999L).header(HttpHeaders.AUTHORIZATION, token), 404);

        assertThat(fromFilterChain.keySet()).isEqualTo(fromController.keySet());
    }

    /**
     * 403 za nedostatočnú rolu ({@code @PreAuthorize("hasRole('ADMIN')")} na
     * {@code UserController#findAll}) — token je platný, len rola nestačí. Metódová bezpečnosť
     * beží vnútri servletu, takže odpoveď skladá {@code GlobalExceptionHandler} a jej tvar musí
     * byť rovnaký ako pri 401 z filter chainu. Presnú hlášku zámerne nepripíname — pri tejto
     * vetve je to reťazec zo Spring Security ({@code AccessDeniedException.getMessage()}), nie
     * náš konštant, takže by test viazal na internú hodnotu frameworku.
     */
    @Test
    void insufficientRoleIsForbiddenWithUnifiedBody() throws Exception {
        String userToken = registerAndLogin("non-admin");

        Map<String, Object> body = errorBody(
                get("/api/users").header(HttpHeaders.AUTHORIZATION, userToken), 403);

        assertThat(body.keySet()).isEqualTo(errorBody(get(PROTECTED_PATH), 401).keySet());
        assertThat(body.get("path")).isEqualTo("/api/users");
    }

    @Test
    void adminPassesTheSameRoleCheck() throws Exception {
        String adminToken = adminToken();

        mockMvc.perform(get("/api/users").header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                // Bezpečnostné pravidlo 2 aj na zozname používateľov.
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }

    // --- pomocné metódy ---------------------------------------------------------------------

    private Map<String, Object> errorBody(RequestBuilder request, int expectedStatus) throws Exception {
        String body = mockMvc.perform(request)
                .andExpect(status().is(expectedStatus))
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readValue(body, new TypeReference<Map<String, Object>>() {
        });
    }

    private String expiredToken() {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(SEEDED_USER_EMAIL)
                .claim("role", "USER")
                .issuedAt(Date.from(now.minus(2, ChronoUnit.HOURS)))
                .expiration(Date.from(now.minus(1, ChronoUnit.HOURS)))
                .signWith(keyFrom(JWT_SECRET))
                .compact();
    }

    /** Platný token, ale podpísaný kľúčom, ktorý aplikácia nepozná. */
    private String forgedToken() {
        return Jwts.builder()
                .subject(SEEDED_ADMIN_EMAIL)
                .claim("role", "ADMIN")
                .expiration(Date.from(Instant.now().plus(1, ChronoUnit.HOURS)))
                .signWith(keyFrom("a-completely-different-secret-key-256-bits-long"))
                .compact();
    }

    private static SecretKey keyFrom(String secret) {
        return Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
    }
}
