package sk.taskmanagement.andrejtoth.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import sk.taskmanagement.andrejtoth.common.error.ResourceNotFoundException;
import sk.taskmanagement.andrejtoth.task.dto.ChangeStatusRequest;
import sk.taskmanagement.andrejtoth.task.dto.CreateTaskRequest;
import sk.taskmanagement.andrejtoth.task.dto.ReassignTaskRequest;
import sk.taskmanagement.andrejtoth.task.dto.TaskResponse;
import sk.taskmanagement.andrejtoth.task.dto.UpdateTaskRequest;
import sk.taskmanagement.andrejtoth.user.Role;
import sk.taskmanagement.andrejtoth.user.User;
import sk.taskmanagement.andrejtoth.user.UserRepository;

/**
 * Autorizačné pravidlá nad úlohami — jadro zadania, preto sú pokryté unit testami, kde je
 * každý scenár izolovaný a nezávisí od databázy ani od bezpečnostného kontextu.
 *
 * <p>{@code TaskMapper} sa zámerne nemockuje: je to čistá funkcia bez závislostí, takže mock by
 * len zakryl skutočný obsah odpovede a testy by tvrdili menej ({@code TaskResponse} by bol
 * návratová hodnota mocku, nie výsledok mapovania). Mockované sú len repozitáre, teda hranica
 * k databáze.
 *
 * <p>Čo tu zámerne <b>nie je</b>: preradenie vlastníka nesmie USER (bezpečnostné pravidlo 4).
 * Toto pravidlo nevynucuje {@code TaskService}, ale {@code @PreAuthorize} na
 * {@code TaskController} — unit test služby by ho preto nedokázal overiť inak, než že by
 * zopakoval predpoklad. Pokrýva ho integračný test cez celý filter chain.
 */
@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    private static final String ADMIN_EMAIL = "admin@example.test";
    private static final String OWNER_EMAIL = "owner@example.test";
    private static final String STRANGER_EMAIL = "stranger@example.test";

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private UserRepository userRepository;

    private TaskService taskService;

    private User admin;
    private User owner;
    private User stranger;
    private Task task;

    @BeforeEach
    void setUp() {
        taskService = new TaskService(taskRepository, userRepository, new TaskMapper());

        admin = user(1L, ADMIN_EMAIL, Role.ADMIN);
        owner = user(2L, OWNER_EMAIL, Role.USER);
        stranger = user(3L, STRANGER_EMAIL, Role.USER);

        task = new Task();
        task.setId(10L);
        task.setTitle("Write API documentation");
        task.setDescription("Describe every endpoint.");
        task.setStatus(TaskStatus.NEW);
        task.setOwner(owner);
    }

    // --- čítanie jednej úlohy ---------------------------------------------------------------

    @Test
    void ownerCanReadOwnTask() {
        givenCurrentUser(owner);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));

        TaskResponse response = taskService.findById(10L, OWNER_EMAIL);

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.owner().id()).isEqualTo(owner.getId());
    }

    @Test
    void userCannotReadForeignTask() {
        givenCurrentUser(stranger);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> taskService.findById(10L, STRANGER_EMAIL))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void adminCanReadForeignTask() {
        givenCurrentUser(admin);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));

        TaskResponse response = taskService.findById(10L, ADMIN_EMAIL);

        assertThat(response.id()).isEqualTo(10L);
    }

    /**
     * Neexistujúca úloha končí ako 404 skôr, než sa vôbec vyhodnotí vlastníctvo. Je to vedomé:
     * opačné poradie by z odpovede spravilo orákulum, ktoré id v systéme existujú.
     */
    @Test
    void missingTaskIsNotFound() {
        when(taskRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.findById(999L, OWNER_EMAIL))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // --- vytvorenie úlohy (R4) --------------------------------------------------------------

    @Test
    void userCreatingWithoutOwnerIdBecomesTheOwner() {
        givenCurrentUser(owner);
        givenSaveReturnsArgument();

        TaskResponse response = taskService.create(new CreateTaskRequest("New task", null, null), OWNER_EMAIL);

        assertThat(response.owner().id()).isEqualTo(owner.getId());
        // Nová úloha vždy začína ako NEW — status sa cez create request nedá zvoliť.
        assertThat(response.status()).isEqualTo(TaskStatus.NEW);
    }

    @Test
    void userCreatingWithOwnIdIsAllowed() {
        givenCurrentUser(owner);
        givenSaveReturnsArgument();

        TaskResponse response = taskService.create(
                new CreateTaskRequest("New task", null, owner.getId()), OWNER_EMAIL);

        assertThat(response.owner().id()).isEqualTo(owner.getId());
        // Vlastník je prihlásený používateľ, takže sa nedohľadáva cez repozitár.
        verify(userRepository, never()).findById(anyLong());
    }

    /**
     * R4: cudzí {@code ownerId} od bežného používateľa je 403, nie tiché prepísanie na vlastné
     * id. Klient sa má dozvedieť, že to nesmie — inak by si myslel, že úlohu niekomu priradil.
     */
    @Test
    void userCreatingWithForeignOwnerIdIsRejected() {
        givenCurrentUser(stranger);

        assertThatThrownBy(() -> taskService.create(
                new CreateTaskRequest("New task", null, owner.getId()), STRANGER_EMAIL))
                .isInstanceOf(AccessDeniedException.class);

        verify(taskRepository, never()).save(any(Task.class));
    }

    @Test
    void adminCanCreateTaskForAnotherUser() {
        givenCurrentUser(admin);
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));
        givenSaveReturnsArgument();

        TaskResponse response = taskService.create(
                new CreateTaskRequest("New task", null, owner.getId()), ADMIN_EMAIL);

        assertThat(response.owner().id()).isEqualTo(owner.getId());
    }

    @Test
    void adminCreatingForMissingOwnerIsNotFound() {
        givenCurrentUser(admin);
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.create(
                new CreateTaskRequest("New task", null, 999L), ADMIN_EMAIL))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // --- zmena a mazanie --------------------------------------------------------------------

    @Test
    void ownerCanUpdateOwnTask() {
        givenCurrentUser(owner);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));

        TaskResponse response = taskService.update(10L, new UpdateTaskRequest("Updated", "New body"), OWNER_EMAIL);

        assertThat(response.title()).isEqualTo("Updated");
        assertThat(response.description()).isEqualTo("New body");
    }

    @Test
    void userCannotUpdateForeignTask() {
        givenCurrentUser(stranger);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> taskService.update(
                10L, new UpdateTaskRequest("Hijacked", null), STRANGER_EMAIL))
                .isInstanceOf(AccessDeniedException.class);

        // Kontrola musí prebehnúť pred zápisom — inak by zamietnutá požiadavka aj tak
        // zmenila spravovanú entitu a zmena by sa uložila pri commite transakcie.
        assertThat(task.getTitle()).isEqualTo("Write API documentation");
    }

    @Test
    void ownerCanDeleteOwnTask() {
        givenCurrentUser(owner);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));

        taskService.delete(10L, OWNER_EMAIL);

        verify(taskRepository).delete(task);
    }

    @Test
    void userCannotDeleteForeignTask() {
        givenCurrentUser(stranger);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> taskService.delete(10L, STRANGER_EMAIL))
                .isInstanceOf(AccessDeniedException.class);

        verify(taskRepository, never()).delete(any(Task.class));
    }

    @Test
    void ownerCanChangeStatusOfOwnTask() {
        givenCurrentUser(owner);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));

        TaskResponse response = taskService.changeStatus(10L, new ChangeStatusRequest(TaskStatus.DONE), OWNER_EMAIL);

        assertThat(response.status()).isEqualTo(TaskStatus.DONE);
    }

    @Test
    void userCannotChangeStatusOfForeignTask() {
        givenCurrentUser(stranger);
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> taskService.changeStatus(
                10L, new ChangeStatusRequest(TaskStatus.DONE), STRANGER_EMAIL))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(task.getStatus()).isEqualTo(TaskStatus.NEW);
    }

    @Test
    void reassignOwnerMovesTaskToNewOwner() {
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(userRepository.findById(stranger.getId())).thenReturn(Optional.of(stranger));

        TaskResponse response = taskService.reassignOwner(10L, new ReassignTaskRequest(stranger.getId()));

        assertThat(response.owner().id()).isEqualTo(stranger.getId());
    }

    @Test
    void reassignToMissingOwnerIsNotFound() {
        when(taskRepository.findById(10L)).thenReturn(Optional.of(task));
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> taskService.reassignOwner(10L, new ReassignTaskRequest(999L)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // --- výpis: stránkovanie a triedenie (R5) -----------------------------------------------

    /**
     * R5: bez capnutia by si klient jedným requestom ({@code size=1000000}) vypýtal celú tabuľku.
     * Prekročená hodnota sa potichu zreže na maximum namiesto 400 — ide o obmedzenie, nie o chybu
     * klienta.
     */
    @Test
    void pageSizeIsCappedAtHundred() {
        givenCurrentUser(owner);
        givenEmptyPage();

        taskService.findAll(null, null, 0, 1_000_000, null, OWNER_EMAIL);

        assertThat(capturedPageable().getPageSize()).isEqualTo(100);
    }

    /**
     * R5: {@code sort} mimo whitelistu ({@code id}, {@code title}, {@code status},
     * {@code createdAt}) spadne na default. Bez toho by {@code sort=password} bol platný dopyt,
     * z ktorého sa dá po znakoch odvodzovať hash hesla.
     */
    @Test
    void sortOutsideWhitelistFallsBackToId() {
        givenCurrentUser(owner);
        givenEmptyPage();

        taskService.findAll(null, null, 0, 20, "password,desc", OWNER_EMAIL);

        assertThat(capturedPageable().getSort()).isEqualTo(Sort.by(Sort.Direction.ASC, "id"));
    }

    @Test
    void whitelistedSortIsApplied() {
        givenCurrentUser(owner);
        givenEmptyPage();

        taskService.findAll(null, null, 0, 20, "createdAt,desc", OWNER_EMAIL);

        assertThat(capturedPageable().getSort()).isEqualTo(Sort.by(Sort.Direction.DESC, "createdAt"));
    }

    @Test
    void negativePageFallsBackToFirstPage() {
        givenCurrentUser(owner);
        givenEmptyPage();

        taskService.findAll(null, null, -5, 20, null, OWNER_EMAIL);

        assertThat(capturedPageable().getPageNumber()).isZero();
    }

    // --- pomocné metódy ---------------------------------------------------------------------

    private static User user(Long id, String email, Role role) {
        User user = new User();
        user.setId(id);
        user.setFirstName("First");
        user.setSurname("Last");
        user.setEmail(email);
        user.setPassword("irrelevant-hash");
        user.setRole(role);
        return user;
    }

    private void givenCurrentUser(User user) {
        when(userRepository.findByEmail(user.getEmail())).thenReturn(Optional.of(user));
    }

    /** {@code save} vracia svoj argument, tak ako reálny repozitár vracia spravovanú entitu. */
    private void givenSaveReturnsArgument() {
        when(taskRepository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void givenEmptyPage() {
        when(taskRepository.findAll(ArgumentMatchers.<Specification<Task>>any(), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));
    }

    private Pageable capturedPageable() {
        ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
        verify(taskRepository).findAll(ArgumentMatchers.<Specification<Task>>any(), captor.capture());
        return captor.getValue();
    }
}
