package sk.taskmanagement.andrejtoth.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import sk.taskmanagement.andrejtoth.AbstractIntegrationTest;

/**
 * {@code PUT /api/users/{id}} cez HTTP. Unit testy {@code UserServiceTest} overujú tie isté
 * pravidlá proti mockom, čo pri dvoch z nich nestačí:
 *
 * <ul>
 *   <li><b>Eskalácia roly</b> je reálny útočný vektor — {@code UpdateUserRequest} pole
 *       {@code role} má, takže si ho klient vie poslať. Unit test nevidí, či controller posiela
 *       do service identitu z tokenu, ani či sa {@code AccessDeniedException} naozaj premietne
 *       na 403.</li>
 *   <li><b>R3</b> stojí na {@code existsByEmailAndIdNot}. Zámena za {@code existsByEmail} je
 *       sémantická chyba, ktorú Spring pri štarte nezachytí a mock zopakuje bez námietok —
 *       prejaví sa až tým, že si používateľ neuloží vlastný nezmenený email.</li>
 * </ul>
 */
class UserApiIntegrationTest extends AbstractIntegrationTest {

    /**
     * Bezpečnostné pravidlo 1: rolu mení výhradne ADMIN. Test nekončí pri stavovom kóde —
     * kontroluje aj, že rola v databáze zostala nezmenená, takže by neprešiel ani vtedy, keby
     * sa zmena zapísala a 403 sa vrátilo až potom.
     */
    @Test
    void userCannotEscalateOwnRoleThroughApi() throws Exception {
        RegisteredUser account = registerUser("escalation");
        String token = bearerTokenFor(account.email(), DEFAULT_PASSWORD);

        mockMvc.perform(put("/api/users/{id}", account.id())
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(account.email(), null, "ADMIN"))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(get("/api/users/{id}", account.id()).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("USER"));
    }

    /** R3: vlastný, nezmenený email nesmie kolidovať sám so sebou. */
    @Test
    void userCanSaveProfileWithUnchangedEmail() throws Exception {
        RegisteredUser account = registerUser("unchanged-email");
        String token = bearerTokenFor(account.email(), DEFAULT_PASSWORD);

        mockMvc.perform(put("/api/users/{id}", account.id())
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(account.email(), null, null))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(account.email()))
                .andExpect(jsonPath("$.password").doesNotExist());
    }

    /** R3: email obsadený iným účtom je 409, nie 500 z unique constraintu. */
    @Test
    void updateToEmailOfAnotherUserIsConflict() throws Exception {
        RegisteredUser victim = registerUser("taken");
        RegisteredUser account = registerUser("colliding");
        String token = bearerTokenFor(account.email(), DEFAULT_PASSWORD);

        mockMvc.perform(put("/api/users/{id}", account.id())
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(victim.email(), null, null))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    @Test
    void userCannotUpdateForeignAccount() throws Exception {
        RegisteredUser victim = registerUser("victim");
        String attackerToken = registerAndLogin("attacker");

        mockMvc.perform(put("/api/users/{id}", victim.id())
                        .header(HttpHeaders.AUTHORIZATION, attackerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(victim.email(), null, null))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCanChangeRoleOfAnotherUser() throws Exception {
        RegisteredUser account = registerUser("promoted");
        String adminToken = adminToken();

        mockMvc.perform(put("/api/users/{id}", account.id())
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(account.email(), null, "ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"));
    }

    /**
     * Nové heslo sa musí re-hashovať tak, aby s ním prešiel login — to je jediný dôkaz, že sa
     * uložilo cez {@code PasswordEncoder} a nie ako čistý text. Unit test overí len volanie
     * encodera, nie že výsledok BCrypt neskôr naozaj sedí.
     */
    @Test
    void changedPasswordReplacesTheOldOneForLogin() throws Exception {
        RegisteredUser account = registerUser("password-change");
        String token = bearerTokenFor(account.email(), DEFAULT_PASSWORD);
        String newPassword = "BrandNewPassword456!";

        mockMvc.perform(put("/api/users/{id}", account.id())
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(account.email(), newPassword, null))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", account.email(), "password", newPassword))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", account.email(), "password", DEFAULT_PASSWORD))))
                .andExpect(status().isUnauthorized());
    }

    /** Vynechané heslo ponecháva pôvodné — inak by každý update profilu odhlásil používateľa. */
    @Test
    void updateWithoutPasswordKeepsTheCurrentOne() throws Exception {
        RegisteredUser account = registerUser("keep-password");
        String token = bearerTokenFor(account.email(), DEFAULT_PASSWORD);

        mockMvc.perform(put("/api/users/{id}", account.id())
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(updateRequest(account.email(), null, null))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", account.email(), "password", DEFAULT_PASSWORD))))
                .andExpect(status().isOk());
    }

    /** {@code HashMap}, nie {@code Map.of} — voliteľné polia sa posielajú aj ako {@code null}. */
    private static Map<String, Object> updateRequest(String email, String password, String role) {
        Map<String, Object> request = new HashMap<>();
        request.put("firstName", "Updated");
        request.put("surname", "Name");
        request.put("email", email);
        request.put("password", password);
        request.put("role", role);
        return request;
    }
}
