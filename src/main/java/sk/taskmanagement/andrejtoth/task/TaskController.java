package sk.taskmanagement.andrejtoth.task;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import sk.taskmanagement.andrejtoth.common.PagedResponse;
import sk.taskmanagement.andrejtoth.common.error.ErrorResponse;
import sk.taskmanagement.andrejtoth.task.dto.ChangeStatusRequest;
import sk.taskmanagement.andrejtoth.task.dto.CreateTaskRequest;
import sk.taskmanagement.andrejtoth.task.dto.ReassignTaskRequest;
import sk.taskmanagement.andrejtoth.task.dto.TaskResponse;
import sk.taskmanagement.andrejtoth.task.dto.UpdateTaskRequest;

/**
 * CRUD a súvisiace operácie nad úlohami. Rovnako ako {@code UserController} berie
 * z {@code Authentication} len email volajúceho a necháva rozhodnutie o prístupe na
 * {@code TaskService} — okrem {@link #reassignOwner}, kde na zamietnutie stačí kontrola roly
 * (bezpečnostné pravidlo 5).
 */
@RestController
@RequestMapping("/api/tasks")
@Tag(name = "Tasks", description = "Správa úloh — USER nad vlastnými, ADMIN nad všetkými")
@SecurityRequirement(name = "bearerAuth")
public class TaskController {

    private final TaskService taskService;

    public TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @Operation(
            summary = "Vytvorenie úlohy",
            description = "USER vytvorí úlohu vždy pod sebou; ak pošle cudzí ownerId, dostane 403. "
                    + "Cudzieho vlastníka smie zadať len ADMIN."
    )
    @ApiResponse(responseCode = "201", description = "Úloha vytvorená")
    @ApiResponse(responseCode = "403", description = "USER zadal cudzí ownerId",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PostMapping
    public ResponseEntity<TaskResponse> create(@Valid @RequestBody CreateTaskRequest request, Authentication authentication) {
        TaskResponse response = taskService.create(request, authentication.getName());
        return ResponseEntity.created(URI.create("/api/tasks/" + response.id())).body(response);
    }

    @Operation(summary = "Detail úlohy", description = "USER vidí len vlastné úlohy, ADMIN všetky.")
    @ApiResponse(responseCode = "200", description = "Nájdená úloha")
    @ApiResponse(responseCode = "403", description = "Prístup k cudzej úlohe",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Úloha neexistuje",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @GetMapping("/{id}")
    public TaskResponse findById(@PathVariable Long id, Authentication authentication) {
        return taskService.findById(id, authentication.getName());
    }

    /**
     * {@code status} a {@code title} sú voliteľné filtre, {@code page}/{@code size}/{@code sort}
     * stránkujú a triedia výsledok. Samotné obmedzenie na vlastné úlohy pre {@code USER} tu nie
     * je vidno zámerne — deje sa v {@code TaskService} podľa prihláseného používateľa, nie podľa
     * toho, čo si klient pošle v query stringu (bezpečnostné pravidlo 3).
     */
    @Operation(
            summary = "Zoznam úloh so stránkovaním, filtrom a hľadaním",
            description = "USER dostane len vlastné úlohy — filter podľa vlastníctva sa aplikuje v "
                    + "service vrstve, nie cez query parameter. `size` je capnuté na 100, `sort` len "
                    + "z whitelistu polí."
    )
    @ApiResponse(responseCode = "200", description = "Stránka úloh")
    @GetMapping
    public PagedResponse<TaskResponse> findAll(
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) String title,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "id,asc") String sort,
            Authentication authentication
    ) {
        return taskService.findAll(status, title, page, size, sort, authentication.getName());
    }

    @Operation(summary = "Úprava úlohy", description = "USER môže meniť len vlastné úlohy, ADMIN všetky.")
    @ApiResponse(responseCode = "200", description = "Úloha upravená")
    @ApiResponse(responseCode = "403", description = "Úprava cudzej úlohy",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Úloha neexistuje",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PutMapping("/{id}")
    public TaskResponse update(
            @PathVariable Long id,
            @Valid @RequestBody UpdateTaskRequest request,
            Authentication authentication
    ) {
        return taskService.update(id, request, authentication.getName());
    }

    @Operation(summary = "Zmazanie úlohy", description = "USER môže mazať len vlastné úlohy, ADMIN všetky.")
    @ApiResponse(responseCode = "204", description = "Úloha zmazaná")
    @ApiResponse(responseCode = "403", description = "Zmazanie cudzej úlohy",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Úloha neexistuje",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, Authentication authentication) {
        taskService.delete(id, authentication.getName());
    }

    @Operation(summary = "Zmena stavu úlohy", description = "Vlastník úlohy aj ADMIN.")
    @ApiResponse(responseCode = "200", description = "Stav zmenený")
    @ApiResponse(responseCode = "403", description = "Zmena stavu cudzej úlohy",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Úloha neexistuje",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PatchMapping("/{id}/status")
    public TaskResponse changeStatus(
            @PathVariable Long id,
            @Valid @RequestBody ChangeStatusRequest request,
            Authentication authentication
    ) {
        return taskService.changeStatus(id, request, authentication.getName());
    }

    /**
     * Preradenie vlastníka je len pre ADMIN — stačí kontrola roly, preto {@code @PreAuthorize}
     * priamo tu (rovnako ako {@code UserController#findAll}), bez ownership vetvy v service.
     * Prečo {@code PATCH} a samostatný endpoint namiesto rozšírenia {@code PUT} je v tele
     * commitu.
     */
    @Operation(summary = "Preradenie úlohy na iného vlastníka", description = "Len pre ADMIN.")
    @ApiResponse(responseCode = "200", description = "Úloha preradená")
    @ApiResponse(responseCode = "403", description = "Nedostatočné oprávnenie (nie ADMIN)",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @ApiResponse(responseCode = "404", description = "Úloha alebo nový vlastník neexistuje",
            content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    @PatchMapping("/{id}/owner")
    @PreAuthorize("hasRole('ADMIN')")
    public TaskResponse reassignOwner(@PathVariable Long id, @Valid @RequestBody ReassignTaskRequest request) {
        return taskService.reassignOwner(id, request);
    }
}
