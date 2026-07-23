package sk.taskmanagement.andrejtoth.task;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import sk.taskmanagement.andrejtoth.AbstractIntegrationTest;

/**
 * Vlastníctvo úloh cez celý stack — od tokenu v hlavičke až po dopyt do databázy.
 *
 * <p>Unit testy {@code TaskServiceTest} overujú tie isté pravidlá izolovane a rýchlejšie; tu
 * ide o to, že sú aj naozaj zapojené: že sa prihlásený používateľ dostane z tokenu do service
 * vrstvy, že {@code @PreAuthorize} na preradenie vlastníka skutočne beží (to unit test služby
 * principiálne nedokáže) a že filter podľa vlastníka pri výpise vzniká v service, nie
 * z query parametra.
 */
class TaskApiIntegrationTest extends AbstractIntegrationTest {

    // --- základný tok -----------------------------------------------------------------------

    @Test
    void userCreatesAndReadsOwnTask() throws Exception {
        RegisteredUser owner = registerUser("owner");
        String token = bearerTokenFor(owner.email(), DEFAULT_PASSWORD);

        String body = mockMvc.perform(post("/api/tasks")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "First task", "description", "Body"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("NEW"))
                .andExpect(jsonPath("$.owner.id").value((int) owner.id()))
                .andExpect(jsonPath("$.createdAt").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();

        long taskId = objectMapper.readTree(body).get("id").asLong();

        mockMvc.perform(get("/api/tasks/{id}", taskId).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("First task"));
    }

    @Test
    void createReturnsLocationHeaderOfTheNewTask() throws Exception {
        String token = registerAndLogin("location");

        mockMvc.perform(post("/api/tasks")
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Task with location"))))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, Matchers.matchesRegex("/api/tasks/\\d+")));
    }

    // --- vlastníctvo (bezpečnostné pravidlo 3) ----------------------------------------------

    @Test
    void foreignUserCannotReadTask() throws Exception {
        String ownerToken = registerAndLogin("owner");
        String strangerToken = registerAndLogin("stranger");
        long taskId = createTask(ownerToken, "Private task");

        mockMvc.perform(get("/api/tasks/{id}", taskId).header(HttpHeaders.AUTHORIZATION, strangerToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.path").value("/api/tasks/" + taskId));
    }

    /**
     * Obmedzenie „USER vidí len svoje úlohy" sa skladá v service vrstve, nie z query parametra
     * — klient si ho teda nevie vypnúť. Test hľadá podľa unikátneho titulku, aby netvrdil nič
     * o celkových počtoch (testy zdieľajú databázu, viď {@code AbstractIntegrationTest}).
     */
    @Test
    void listingIsLimitedToOwnTasks() throws Exception {
        String ownerToken = registerAndLogin("owner");
        String strangerToken = registerAndLogin("stranger");
        String title = "Listing probe " + UUID.randomUUID();
        createTask(ownerToken, title);

        mockMvc.perform(get("/api/tasks").param("title", title)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value(title));

        mockMvc.perform(get("/api/tasks").param("title", title)
                        .header(HttpHeaders.AUTHORIZATION, strangerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void adminSeesTasksOfEveryUser() throws Exception {
        String ownerToken = registerAndLogin("owner");
        String adminToken = adminToken();
        String title = "Admin visibility probe " + UUID.randomUUID();
        long taskId = createTask(ownerToken, title);

        mockMvc.perform(get("/api/tasks/{id}", taskId).header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tasks").param("title", title)
                        .header(HttpHeaders.AUTHORIZATION, adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value(title));
    }

    @Test
    void foreignUserCannotUpdateOrDeleteTask() throws Exception {
        String ownerToken = registerAndLogin("owner");
        String strangerToken = registerAndLogin("stranger");
        long taskId = createTask(ownerToken, "Protected task");

        mockMvc.perform(put("/api/tasks/{id}", taskId)
                        .header(HttpHeaders.AUTHORIZATION, strangerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Hijacked", "description", "Rewritten"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(patch("/api/tasks/{id}/status", taskId)
                        .header(HttpHeaders.AUTHORIZATION, strangerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "DONE"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/tasks/{id}", taskId).header(HttpHeaders.AUTHORIZATION, strangerToken))
                .andExpect(status().isForbidden());

        // Úloha musí byť nedotknutá — zamietnutá požiadavka nesmie nič zmeniť. Kontrola
        // vlastníctva teda musí bežať pred zápisom do spravovanej entity, inak by sa zmena
        // aj tak uložila pri commite transakcie.
        mockMvc.perform(get("/api/tasks/{id}", taskId).header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Protected task"))
                .andExpect(jsonPath("$.status").value("NEW"));
    }

    @Test
    void ownerCanUpdateOwnTask() throws Exception {
        String token = registerAndLogin("owner");
        long taskId = createTask(token, "Original title");

        mockMvc.perform(put("/api/tasks/{id}", taskId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", "Updated title", "description", "Updated body"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated title"))
                .andExpect(jsonPath("$.description").value("Updated body"))
                // PUT mení len obsah — status a vlastník majú vlastné PATCH endpointy.
                .andExpect(jsonPath("$.status").value("NEW"));
    }

    @Test
    void ownerCanChangeStatusAndDeleteOwnTask() throws Exception {
        String token = registerAndLogin("owner");
        long taskId = createTask(token, "Task to finish");

        mockMvc.perform(patch("/api/tasks/{id}/status", taskId)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "DONE"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DONE"));

        mockMvc.perform(delete("/api/tasks/{id}", taskId).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/tasks/{id}", taskId).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isNotFound());
    }

    // --- cudzí ownerId pri create (R4) ------------------------------------------------------

    @Test
    void userCannotCreateTaskForAnotherUser() throws Exception {
        RegisteredUser victim = registerUser("victim");
        String attackerToken = registerAndLogin("attacker");

        Map<String, Object> request = new HashMap<>();
        request.put("title", "Task pushed onto somebody else");
        request.put("ownerId", victim.id());

        mockMvc.perform(post("/api/tasks")
                        .header(HttpHeaders.AUTHORIZATION, attackerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(request)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void adminCanCreateTaskForAnotherUser() throws Exception {
        RegisteredUser target = registerUser("target");
        String adminToken = adminToken();

        Map<String, Object> request = new HashMap<>();
        request.put("title", "Assigned by admin");
        request.put("ownerId", target.id());

        mockMvc.perform(post("/api/tasks")
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.owner.id").value((int) target.id()));
    }

    // --- preradenie vlastníka (bezpečnostné pravidlo 4) -------------------------------------

    /**
     * Toto pravidlo drží {@code @PreAuthorize("hasRole('ADMIN')")} na controlleri, nie
     * {@code TaskService} — unit test služby ho preto nedokáže overiť a bez tohto testu by
     * jeho odstránenie prešlo bez povšimnutia.
     */
    @Test
    void userCannotReassignTaskOwner() throws Exception {
        String ownerToken = registerAndLogin("owner");
        RegisteredUser other = registerUser("other");
        long taskId = createTask(ownerToken, "Task to steal");

        mockMvc.perform(patch("/api/tasks/{id}/owner", taskId)
                        .header(HttpHeaders.AUTHORIZATION, ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("ownerId", other.id()))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void adminCanReassignTaskOwner() throws Exception {
        String ownerToken = registerAndLogin("owner");
        RegisteredUser newOwner = registerUser("new-owner");
        String adminToken = adminToken();
        long taskId = createTask(ownerToken, "Task to hand over");

        mockMvc.perform(patch("/api/tasks/{id}/owner", taskId)
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("ownerId", newOwner.id()))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.owner.id").value((int) newOwner.id()));

        // Pôvodný vlastník po preradení stráca prístup — vlastníctvo je jediný nosič pravidla.
        mockMvc.perform(get("/api/tasks/{id}", taskId).header(HttpHeaders.AUTHORIZATION, ownerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void reassignToMissingUserReturnsNotFound() throws Exception {
        String ownerToken = registerAndLogin("owner");
        String adminToken = adminToken();
        long taskId = createTask(ownerToken, "Task with a bad reassignment");

        mockMvc.perform(patch("/api/tasks/{id}/owner", taskId)
                        .header(HttpHeaders.AUTHORIZATION, adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("ownerId", 999_999_999))))
                .andExpect(status().isNotFound());
    }

    // --- stránkovanie a triedenie (R5) ------------------------------------------------------

    @Test
    void pageSizeIsCappedAtHundred() throws Exception {
        String token = registerAndLogin("pagination");

        mockMvc.perform(get("/api/tasks").param("size", "1000000")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size").value(100));
    }

    /**
     * {@code sort=password} nesmie skončiť ani ako 500, ani ako platné triedenie podľa hesla —
     * ticho spadne na default. Odpoveď je bežných 200, takže z nej klient o existencii poľa
     * nič nevyčíta.
     */
    @Test
    void sortOutsideWhitelistIsIgnored() throws Exception {
        String token = registerAndLogin("sorting");

        mockMvc.perform(get("/api/tasks").param("sort", "password,desc")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray());
    }

    @Test
    void statusFilterReturnsOnlyMatchingTasks() throws Exception {
        String token = registerAndLogin("filter");
        long done = createTask(token, "Filter probe done " + UUID.randomUUID());
        createTask(token, "Filter probe new " + UUID.randomUUID());

        mockMvc.perform(patch("/api/tasks/{id}/status", done)
                        .header(HttpHeaders.AUTHORIZATION, token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("status", "DONE"))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/tasks").param("status", "DONE")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", Matchers.hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value((int) done));
    }

    @Test
    void unknownStatusValueIsClientError() throws Exception {
        String token = registerAndLogin("bad-status");

        mockMvc.perform(get("/api/tasks").param("status", "NOT_A_STATUS")
                        .header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    // --- R2: mazanie používateľa, ktorý vlastní úlohy ---------------------------------------

    /**
     * R2 je pozorovateľné až vtedy, keď účet nejakú úlohu naozaj má — preto je test tu a nie
     * pri používateľoch. Odpoveď je 409, nie kaskádové zmazanie: dáta sa nemajú ticho strácať.
     */
    @Test
    void deletingUserWhoOwnsTasksIsConflict() throws Exception {
        RegisteredUser owner = registerUser("owner-with-tasks");
        String token = bearerTokenFor(owner.email(), DEFAULT_PASSWORD);
        createTask(token, "Task blocking account removal");

        mockMvc.perform(delete("/api/users/{id}", owner.id()).header(HttpHeaders.AUTHORIZATION, token))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));
    }

    // --- pomocné metódy ---------------------------------------------------------------------

    private long createTask(String bearerToken, String title) throws Exception {
        String body = mockMvc.perform(post("/api/tasks")
                        .header(HttpHeaders.AUTHORIZATION, bearerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("title", title))))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();

        return objectMapper.readTree(body).get("id").asLong();
    }
}
