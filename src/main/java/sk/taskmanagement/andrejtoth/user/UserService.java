package sk.taskmanagement.andrejtoth.user;

import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import sk.taskmanagement.andrejtoth.common.error.DuplicateEmailException;
import sk.taskmanagement.andrejtoth.common.error.ResourceNotFoundException;
import sk.taskmanagement.andrejtoth.common.error.UserHasTasksException;
import sk.taskmanagement.andrejtoth.task.TaskRepository;
import sk.taskmanagement.andrejtoth.user.dto.UpdateUserRequest;
import sk.taskmanagement.andrejtoth.user.dto.UserResponse;

/**
 * Biznis logika a autorizačné pravidlá nad entitou {@code User} (bezpečnostné pravidlo 5:
 * autorizácia podľa vlastníctva patrí sem, nie do controllera).
 *
 * <p>Metódy nad konkrétnym {@code id} preberajú email prihláseného používateľa ako
 * jednoduchý {@code String}, nie {@code Authentication}/{@code SecurityContextHolder} priamo
 * — vďaka tomu ich unit testy (fáza 6) vedia zavolať s ľubovoľným Mockito mockom
 * {@link UserRepository} bez potreby mockovať statický bezpečnostný kontext.
 */
@Service
public class UserService {

    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    public UserService(
            UserRepository userRepository,
            TaskRepository taskRepository,
            PasswordEncoder passwordEncoder,
            UserMapper userMapper
    ) {
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.passwordEncoder = passwordEncoder;
        this.userMapper = userMapper;
    }

    /**
     * Zoznam všetkých používateľov. Bez ownership obmedzenia — prístup je vyhradený pre ADMIN
     * už na úrovni {@code @PreAuthorize} v controlleri, lebo tu stačí kontrola roly
     * (bezpečnostné pravidlo 5) a netreba kvôli tomu volať {@code assertCanAccess}.
     */
    @Transactional(readOnly = true)
    public List<UserResponse> findAll() {
        return userRepository.findAll().stream()
                .map(userMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse findById(Long id, String currentUserEmail) {
        User target = getOrThrow(id);
        assertCanAccess(target, currentUser(currentUserEmail));
        return userMapper.toResponse(target);
    }

    /**
     * Update vlastného profilu (USER) aj ľubovoľného účtu (ADMIN). Email sa normalizuje na
     * malé písmená rovnako ako pri registrácii (R3), zmena roly je vyhradená pre ADMIN
     * (bezpečnostné pravidlo 1) a prázdne heslo v requeste ponecháva pôvodný hash.
     */
    @Transactional
    public UserResponse update(Long id, UpdateUserRequest request, String currentUserEmail) {
        User target = getOrThrow(id);
        User currentUser = currentUser(currentUserEmail);
        assertCanAccess(target, currentUser);

        String email = request.email().toLowerCase();
        if (userRepository.existsByEmailAndIdNot(email, id)) {
            throw new DuplicateEmailException("Email is already registered");
        }

        // Rovnaká hodnota roly (typicky formulár, ktorý si posiela späť aktuálny stav) je
        // neškodná pre kohokoľvek. Skutočná zmena je vyhradená pre ADMIN — nie ticho
        // ignorovaná, ale explicitne odmietnutá (403), rovnako ako cudzí ownerId pri task (R4).
        if (request.role() != null && request.role() != target.getRole()) {
            if (currentUser.getRole() != Role.ADMIN) {
                throw new AccessDeniedException("Only ADMIN can change user role");
            }
            target.setRole(request.role());
        }

        target.setFirstName(request.firstName());
        target.setSurname(request.surname());
        target.setEmail(email);
        // isBlank(), nielen null: @Size(min = 8) na DTO prepustí aj reťazec zo samých
        // medzier (surová dĺžka >= 8), čo by sa inak zahashovalo ako "reálne" heslo.
        if (request.password() != null && !request.password().isBlank()) {
            target.setPassword(passwordEncoder.encode(request.password()));
        }

        return userMapper.toResponse(target);
    }

    /**
     * Zmazanie účtu, ktorý vlastní úlohy, je 409 namiesto kaskádového mazania (R2) —
     * skutočnú poistku drží FK bez {@code ON DELETE CASCADE}, kontrola tu je len kvôli
     * zrozumiteľnej hláške.
     */
    @Transactional
    public void delete(Long id, String currentUserEmail) {
        User target = getOrThrow(id);
        assertCanAccess(target, currentUser(currentUserEmail));

        if (taskRepository.existsByOwnerId(id)) {
            throw new UserHasTasksException("Cannot delete user who owns tasks");
        }
        userRepository.delete(target);
    }

    private User getOrThrow(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private User currentUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    /**
     * Centrálne miesto pre ownership pravidlo „USER vidí/mení len seba, ADMIN všetko"
     * (bezpečnostné pravidlo 5) — nesmie sa kopírovať ako samostatný {@code if} do každej
     * metódy controllera.
     */
    private void assertCanAccess(User target, User currentUser) {
        boolean isAdmin = currentUser.getRole() == Role.ADMIN;
        boolean isSelf = currentUser.getId().equals(target.getId());
        if (!isAdmin && !isSelf) {
            throw new AccessDeniedException("You can only access your own account");
        }
    }
}
