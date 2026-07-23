package sk.taskmanagement.andrejtoth.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import sk.taskmanagement.andrejtoth.AbstractIntegrationTest;
import tools.jackson.core.type.TypeReference;

/**
 * Registrácia a login cez HTTP. Overuje to, čo unit test {@code AuthServiceTest} nedosiahne:
 * skutočné BCrypt overenie hesla proti seed dátam a jednotný tvar chybovej odpovede zloženej
 * až v {@code GlobalExceptionHandler}.
 */
class AuthApiIntegrationTest extends AbstractIntegrationTest {

    @Test
    void registrationCreatesUserWithUserRoleAndWithoutPassword() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(uniqueEmail("jana"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.role").value("USER"))
                // Bezpečnostné pravidlo 2: heslo ani jeho hash nesmie opustiť API.
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    /**
     * Bezpečnostné pravidlo 1 na úrovni HTTP: {@code RegisterRequest} pole {@code role} nemá,
     * takže poslaná hodnota sa pri deserializácii zahodí. Test to fixuje — keby pole raz do DTO
     * pribudlo, verejná registrácia by sa stala cestou k admin účtu.
     */
    @Test
    void registrationCannotAssignAdminRole() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "firstName", "Mallory",
                                "surname", "Attacker",
                                "email", uniqueEmail("mallory"),
                                "password", DEFAULT_PASSWORD,
                                "role", "ADMIN"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void duplicateEmailReturnsConflictInUnifiedShape() throws Exception {
        String email = registerUser("duplicate").email();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.path").value("/api/auth/register"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    /** Rovnaký email inou veľkosťou písmen je ten istý účet — normalizácia v service vrstve. */
    @Test
    void duplicateEmailIsDetectedRegardlessOfLetterCase() throws Exception {
        String email = registerUser("case").email();

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerBody(email.toUpperCase())))
                .andExpect(status().isConflict());
    }

    @Test
    void invalidRegistrationReturnsFieldValidationErrors() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "firstName", "",
                                "surname", "Novakova",
                                "email", "not-an-email",
                                "password", "short"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.validationErrors[*].field")
                        .value(Matchers.hasItems("firstName", "email", "password")));
    }

    /**
     * Prihlásenie seed účtom zároveň overuje, že predgenerované BCrypt hashe v changelogu
     * {@code 003-seed-data} sedia s heslami, ktoré má recenzent v README (R6). Keby sa
     * rozišli, testovacie credentials by nefungovali a chyba by sa objavila až pri odovzdaní.
     */
    @Test
    void seededAdminCanLogIn() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", SEEDED_ADMIN_EMAIL, "password", SEEDED_ADMIN_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                // 3600 = base config `app.jwt.expiration=1h` v sekundách. Jediné miesto, kde sa
                // overí reálny prevod Duration → sekundy (unit test ho má cez mock, teda naslepo).
                .andExpect(jsonPath("$.expiresIn").value(3600));
    }

    @Test
    void seededUserCanLogIn() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", SEEDED_USER_EMAIL, "password", SEEDED_USER_PASSWORD))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    @Test
    void loginAcceptsEmailInAnyLetterCase() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "email", SEEDED_USER_EMAIL.toUpperCase(),
                                "password", SEEDED_USER_PASSWORD))))
                .andExpect(status().isOk());
    }

    /**
     * Bezpečnostné pravidlo 8: neexistujúci email a zlé heslo musia byť z odpovede
     * nerozoznateľné, inak API prezrádza, ktoré emaily sú registrované. Test preto neporovnáva
     * hlášky s očakávaným reťazcom, ale obe odpovede navzájom — pravidlo drží aj vtedy, keď sa
     * text raz zmení.
     */
    @Test
    void failedLoginLooksTheSameForWrongPasswordAndUnknownEmail() throws Exception {
        Map<String, Object> wrongPassword = loginErrorBody(SEEDED_USER_EMAIL, "definitely-not-the-password");
        Map<String, Object> unknownEmail = loginErrorBody("nobody@example.test", SEEDED_USER_PASSWORD);

        assertThat(wrongPassword).isEqualTo(unknownEmail);
    }

    /** Platné telo registrácie s daným emailom — meno/heslo testy v tomto súbore nezaujímajú. */
    private String registerBody(String email) {
        return json(Map.of(
                "firstName", "Jana",
                "surname", "Novakova",
                "email", email,
                "password", DEFAULT_PASSWORD));
    }

    /** Vráti chybovú odpoveď bez polí, ktoré sa medzi dvoma requestmi legitímne líšia. */
    private Map<String, Object> loginErrorBody(String email, String password) throws Exception {
        String body = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().isUnauthorized())
                .andReturn()
                .getResponse()
                .getContentAsString();

        Map<String, Object> parsed = objectMapper.readValue(body, new TypeReference<>() {
        });
        parsed.remove("timestamp");
        return parsed;
    }
}
