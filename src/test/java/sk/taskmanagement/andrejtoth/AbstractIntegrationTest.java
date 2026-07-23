package sk.taskmanagement.andrejtoth;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

/**
 * Spoločný základ integračných testov: celý kontext aplikácie nad reálnym PostgreSQL
 * v kontajneri, volaný cez {@code MockMvc} — teda cez skutočný bezpečnostný filter chain,
 * nie okolo neho. Vďaka tomu sem spadá aj to, čo unit testy služieb principiálne nedosiahnu:
 * kontroly cez {@code @PreAuthorize} a tvar chybových odpovedí spred {@code DispatcherServlet}.
 *
 * <p><b>Prečo Testcontainers a nie H2.</b> Schému vlastní Liquibase, takže test proti H2 by
 * overoval inú databázu, než na akej aplikácia beží — a hlavne by vôbec neoveril samotné
 * migrácie. Tu sa pri štarte kontextu prehrajú všetky changesety vrátane seed dát
 * ({@code 003-seed-data}), takže rozbitá migrácia zhodí testy, nie až nasadenie.
 *
 * <p><b>Závislosť od {@code docker compose}.</b> Žiadna — zadanie to zakazuje a projekt má
 * pritom na classpath vývojové {@code spring-boot-docker-compose}. Pod testom sa nedvíha,
 * lebo {@code spring.docker.compose.skip.in-tests} je defaultne {@code true}. Testy
 * potrebujú len bežiaci Docker daemon kvôli Testcontainers.
 */
@SpringBootTest(properties = {
        // Reálna hodnota chodí z env premennej JWT_SECRET; v testoch musí byť deterministická,
        // aby sa dal zostrojiť token podpísaný tým istým kľúčom (napr. expirovaný, viď
        // SecurityErrorResponseIntegrationTest). HMAC-SHA256 vyžaduje aspoň 256-bitový kľúč.
        "app.jwt.secret=" + AbstractIntegrationTest.JWT_SECRET,
        "app.jwt.expiration=1h"
})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
public abstract class AbstractIntegrationTest {

    public static final String JWT_SECRET = "integration-test-secret-key-with-at-least-256-bits";

    /**
     * Účty zo seed changesetu {@code 003-seed-data}. Testy, ktoré sa nimi prihlasujú, tak
     * mimochodom overia aj to, že predgenerované BCrypt hashe v changelogu naozaj sedia
     * s heslami zdokumentovanými pre recenzenta (R6).
     */
    protected static final String SEEDED_ADMIN_EMAIL = "admin@taskmanagement.sk";
    protected static final String SEEDED_ADMIN_PASSWORD = "Admin123!";
    protected static final String SEEDED_USER_EMAIL = "jana.novakova@taskmanagement.sk";
    protected static final String SEEDED_USER_PASSWORD = "User123!";

    protected static final String DEFAULT_PASSWORD = "Password123!";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    /**
     * Emaily sú unikátne pre každé volanie, lebo testy zámerne nebežia v rollbackovanej
     * transakcii. Testové {@code @Transactional} by držalo persistence context otvorený počas
     * celej požiadavky a zamaskovalo by chyby s LAZY väzbami, ktoré má {@code open-in-view:
     * false} práve odhaliť. Cenou je, že dáta po teste zostávajú — preto sa nikde netvrdí nič
     * o celkových počtoch záznamov, len o konkrétnom obsahu.
     */
    protected String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID() + "@example.test";
    }

    protected String json(Object body) {
        return objectMapper.writeValueAsString(body);
    }

    /** Čerstvo zaregistrovaný účet — {@code id} treba na scenáre s cudzím {@code ownerId} (R4). */
    protected record RegisteredUser(long id, String email) {
    }

    /** Zaregistruje nového používateľa; registrácia mu vždy priradí rolu {@code USER}. */
    protected RegisteredUser registerUser(String emailPrefix) throws Exception {
        String email = uniqueEmail(emailPrefix);
        String body = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of(
                                "firstName", "Test",
                                "surname", "User",
                                "email", email,
                                "password", DEFAULT_PASSWORD))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return new RegisteredUser(objectMapper.readTree(body).get("id").asLong(), email);
    }

    /** Prihlási sa a vráti hodnotu pripravenú priamo do hlavičky {@code Authorization}. */
    protected String bearerTokenFor(String email, String password) throws Exception {
        String response = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("email", email, "password", password))))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return "Bearer " + objectMapper.readTree(response).get("token").asString();
    }

    protected String registerAndLogin(String emailPrefix) throws Exception {
        return bearerTokenFor(registerUser(emailPrefix).email(), DEFAULT_PASSWORD);
    }

    /** Token seed ADMINa — jediné miesto, kde je zviazané, ktoré credentials sú admin. */
    protected String adminToken() throws Exception {
        return bearerTokenFor(SEEDED_ADMIN_EMAIL, SEEDED_ADMIN_PASSWORD);
    }
}
