package sk.taskmanagement.andrejtoth.task;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sk.taskmanagement.andrejtoth.common.PagedResponse;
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
 * Biznis logika a autorizačné pravidlá nad entitou {@code Task} (bezpečnostné pravidlo 5).
 *
 * <p>Rovnako ako {@code UserService} preberá email prihláseného používateľa ako {@code String},
 * nie {@code Authentication} — unit testy (fáza 6) tak vedia službu volať s Mockito mockmi bez
 * bezpečnostného kontextu. Výnimka je {@link #reassignOwner}: je vyhradená pre ADMIN cez
 * {@code @PreAuthorize} priamo na controlleri, lebo tam stačí kontrola roly (bezpečnostné
 * pravidlo 5), takže currentUser tu netreba.
 */
@Service
public class TaskService {

    private static final Set<String> ALLOWED_SORT_PROPERTIES = Set.of("id", "title", "status", "createdAt");
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Direction.ASC, "id");

    private final TaskRepository taskRepository;
    private final UserRepository userRepository;
    private final TaskMapper taskMapper;

    public TaskService(TaskRepository taskRepository, UserRepository userRepository, TaskMapper taskMapper) {
        this.taskRepository = taskRepository;
        this.userRepository = userRepository;
        this.taskMapper = taskMapper;
    }

    /**
     * {@code USER} môže vytvoriť úlohu len pre seba; {@code ADMIN} môže zadať {@code ownerId}
     * ľubovoľného používateľa (R4). Nová úloha vždy začína v stave {@link TaskStatus#NEW} —
     * request DTO status ani neponúka, zmenu rieši {@link #changeStatus}.
     */
    @Transactional
    public TaskResponse create(CreateTaskRequest request, String currentUserEmail) {
        User currentUser = currentUser(currentUserEmail);
        User owner = resolveOwnerForCreate(request.ownerId(), currentUser);

        Task task = new Task();
        task.setTitle(request.title());
        task.setDescription(request.description());
        task.setStatus(TaskStatus.NEW);
        task.setOwner(owner);

        return taskMapper.toResponse(taskRepository.save(task));
    }

    @Transactional(readOnly = true)
    public TaskResponse findById(Long id, String currentUserEmail) {
        Task task = getOrThrow(id);
        assertCanAccess(task, currentUser(currentUserEmail));
        return taskMapper.toResponse(task);
    }

    /**
     * {@code USER} dostane implicitne len svoje úlohy — filter podľa vlastníka sa skladá tu,
     * v service vrstve, nikdy nie z query parametra (bezpečnostné pravidlo 3). {@code status}
     * a {@code title} sú voliteľné a navzájom nezávislé, preto sa skladajú cez
     * {@link Specification} namiesto kombinatoriky odvodených dopytov (viď javadoc
     * {@link TaskRepository}).
     */
    @Transactional(readOnly = true)
    public PagedResponse<TaskResponse> findAll(
            TaskStatus status,
            String title,
            int page,
            int size,
            String sort,
            String currentUserEmail
    ) {
        User currentUser = currentUser(currentUserEmail);

        List<Specification<Task>> specifications = new ArrayList<>();
        specifications.add(TaskSpecifications.fetchOwner());
        if (currentUser.getRole() != Role.ADMIN) {
            specifications.add(TaskSpecifications.hasOwner(currentUser.getId()));
        }
        if (status != null) {
            specifications.add(TaskSpecifications.hasStatus(status));
        }
        if (title != null && !title.isBlank()) {
            specifications.add(TaskSpecifications.titleContains(title));
        }

        Page<Task> result = taskRepository.findAll(Specification.allOf(specifications), buildPageable(page, size, sort));
        return PagedResponse.from(result.map(taskMapper::toResponse));
    }

    @Transactional
    public TaskResponse update(Long id, UpdateTaskRequest request, String currentUserEmail) {
        Task task = getOrThrow(id);
        assertCanAccess(task, currentUser(currentUserEmail));

        task.setTitle(request.title());
        task.setDescription(request.description());

        return taskMapper.toResponse(task);
    }

    @Transactional
    public void delete(Long id, String currentUserEmail) {
        Task task = getOrThrow(id);
        assertCanAccess(task, currentUser(currentUserEmail));
        taskRepository.delete(task);
    }

    /** Zmenu stavu smie urobiť vlastník aj ADMIN — rovnaké pravidlo ako pri update/delete. */
    @Transactional
    public TaskResponse changeStatus(Long id, ChangeStatusRequest request, String currentUserEmail) {
        Task task = getOrThrow(id);
        assertCanAccess(task, currentUser(currentUserEmail));
        task.setStatus(request.status());
        return taskMapper.toResponse(task);
    }

    /**
     * Preradenie na iného vlastníka je len pre ADMIN (bezpečnostné pravidlo 4) — kontrolu roly
     * už robí {@code @PreAuthorize} na controlleri, preto tu nie je parameter currentUser.
     * Neexistujúci {@code ownerId} vracia 404, nie tiché zlyhanie.
     */
    @Transactional
    public TaskResponse reassignOwner(Long id, ReassignTaskRequest request) {
        Task task = getOrThrow(id);
        User newOwner = userRepository.findById(request.ownerId())
                .orElseThrow(() -> new ResourceNotFoundException("Owner not found"));
        task.setOwner(newOwner);
        return taskMapper.toResponse(task);
    }

    private User resolveOwnerForCreate(Long requestedOwnerId, User currentUser) {
        if (requestedOwnerId == null || requestedOwnerId.equals(currentUser.getId())) {
            return currentUser;
        }
        if (currentUser.getRole() != Role.ADMIN) {
            throw new AccessDeniedException("You can only create tasks for yourself");
        }
        return userRepository.findById(requestedOwnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Owner not found"));
    }

    private Task getOrThrow(Long id) {
        return taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
    }

    private User currentUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    /** Centrálne miesto pre ownership pravidlo „USER len svoje úlohy, ADMIN všetko" (pravidlo 5). */
    private void assertCanAccess(Task task, User currentUser) {
        boolean isAdmin = currentUser.getRole() == Role.ADMIN;
        boolean isOwner = task.getOwner().getId().equals(currentUser.getId());
        if (!isAdmin && !isOwner) {
            throw new AccessDeniedException("You can only access your own tasks");
        }
    }

    /**
     * {@code size} je capnuté na {@code MAX_PAGE_SIZE} (R5) — bez toho by si klient jedným
     * requestom vypýtal celú tabuľku. Neplatná/chýbajúca hodnota {@code size} či {@code page}
     * sa potichu nahradí rozumným defaultom namiesto 400 — ide o obmedzenie (clamp), nie
     * o chybu klienta.
     */
    private Pageable buildPageable(int page, int size, String sort) {
        int effectivePage = Math.max(page, 0);
        int effectiveSize = size < 1 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        return PageRequest.of(effectivePage, effectiveSize, parseSort(sort));
    }

    /**
     * {@code sort} akceptuje len whitelistované polia ({@code id}, {@code title},
     * {@code status}, {@code createdAt}) — inak by si klient vypýtal napr. {@code sort=password}
     * (R5). Neznáme pole alebo chýbajúci parameter potichu spadne na predvolené triedenie podľa
     * {@code id}, rovnako ako pri size ide o clamp, nie o 400.
     */
    private Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return DEFAULT_SORT;
        }
        String[] parts = sort.split(",", 2);
        String property = parts[0].trim();
        if (!ALLOWED_SORT_PROPERTIES.contains(property)) {
            return DEFAULT_SORT;
        }
        Sort.Direction direction = parts.length > 1 && parts[1].trim().equalsIgnoreCase("desc")
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;
        return Sort.by(direction, property);
    }
}
