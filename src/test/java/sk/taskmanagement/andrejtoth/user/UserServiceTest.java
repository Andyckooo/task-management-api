package sk.taskmanagement.andrejtoth.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.RecordComponent;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import sk.taskmanagement.andrejtoth.common.error.DuplicateEmailException;
import sk.taskmanagement.andrejtoth.common.error.ResourceNotFoundException;
import sk.taskmanagement.andrejtoth.common.error.UserHasTasksException;
import sk.taskmanagement.andrejtoth.task.TaskRepository;
import sk.taskmanagement.andrejtoth.user.dto.UpdateUserRequest;
import sk.taskmanagement.andrejtoth.user.dto.UserResponse;

/**
 * Autorizačné a doménové pravidlá nad používateľmi. Rovnako ako pri {@code TaskServiceTest} sú
 * mockované len repozitáre a {@code PasswordEncoder} (hranica k databáze a ku kryptografii);
 * {@code UserMapper} je čistá funkcia a používa sa reálny.
 *
 * <p>{@code PasswordEncoder} je mock zámerne — test overuje, <b>že</b> sa heslo hashuje a že sa
 * do entity nedostane surová hodnota, nie ako BCrypt funguje. Reálny encoder by pridal ~100 ms
 * na každý takýto test bez toho, aby čokoľvek dokázal navyše.
 */
@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    private static final String ADMIN_EMAIL = "admin@example.test";
    private static final String USER_EMAIL = "user@example.test";
    private static final String OTHER_EMAIL = "other@example.test";

    @Mock
    private UserRepository userRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UserService userService;

    private User admin;
    private User user;
    private User other;

    @BeforeEach
    void setUp() {
        userService = new UserService(userRepository, taskRepository, passwordEncoder, new UserMapper());

        admin = user(1L, ADMIN_EMAIL, Role.ADMIN);
        user = user(2L, USER_EMAIL, Role.USER);
        other = user(3L, OTHER_EMAIL, Role.USER);
    }

    // --- čítanie ----------------------------------------------------------------------------

    @Test
    void listContainsEveryUserWithoutPassword() {
        when(userRepository.findAll()).thenReturn(List.of(admin, user));

        List<UserResponse> responses = userService.findAll();

        assertThat(responses).extracting(UserResponse::email).containsExactly(ADMIN_EMAIL, USER_EMAIL);
        // Bezpečnostné pravidlo 2 drží tvar UserResponse — record heslo vôbec nemá, takže sa
        // nedá vrátiť ani omylom. Porovnáva sa celá množina polí, nie len neprítomnosť názvu
        // "password": pole pomenované `passwordHash` či `credentials` by cez takú kontrolu
        // prešlo. Takto si pridanie čohokoľvek vynúti vedomé rozhodnutie.
        assertThat(UserResponse.class.getRecordComponents())
                .extracting(RecordComponent::getName)
                .containsExactly("id", "firstName", "surname", "email", "role");
    }

    @Test
    void userCanReadOwnAccount() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        givenCurrentUser(user);

        assertThat(userService.findById(2L, USER_EMAIL).email()).isEqualTo(USER_EMAIL);
    }

    @Test
    void userCannotReadForeignAccount() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(other));
        givenCurrentUser(user);

        assertThatThrownBy(() -> userService.findById(3L, USER_EMAIL))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void adminCanReadForeignAccount() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(user));
        givenCurrentUser(admin);

        assertThat(userService.findById(2L, ADMIN_EMAIL).email()).isEqualTo(USER_EMAIL);
    }

    @Test
    void missingUserIsNotFound() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.findById(999L, USER_EMAIL))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    // --- update: email (R3) -----------------------------------------------------------------

    @Test
    void updateNormalizesEmailToLowercase() {
        givenExistingUser(user);
        givenCurrentUser(user);
        when(userRepository.existsByEmailAndIdNot("new@example.test", 2L)).thenReturn(false);

        UserResponse response = userService.update(2L, request("New@Example.TEST", null, null), USER_EMAIL);

        // Bez normalizácie by `New@Example.TEST` a `new@example.test` boli dva účty —
        // uk_users_email je nad obyčajným varchar, teda case-sensitive.
        assertThat(response.email()).isEqualTo("new@example.test");
    }

    /**
     * R3: rovnaká kontrola ako pri registrácii, inak by kolízia spadla až na unique constrainte
     * ako neošetrená 500. Porovnáva sa cez {@code existsByEmailAndIdNot}, aby si používateľ
     * dokázal uložiť profil s vlastným, nezmeneným emailom.
     */
    @Test
    void updateWithEmailOfAnotherUserIsConflict() {
        givenExistingUser(user);
        givenCurrentUser(user);
        when(userRepository.existsByEmailAndIdNot(OTHER_EMAIL, 2L)).thenReturn(true);

        assertThatThrownBy(() -> userService.update(2L, request(OTHER_EMAIL, null, null), USER_EMAIL))
                .isInstanceOf(DuplicateEmailException.class);
    }

    // --- update: heslo ----------------------------------------------------------------------

    @Test
    void updateRehashesNewPassword() {
        givenExistingUser(user);
        givenCurrentUser(user);
        givenNoEmailCollision();
        when(passwordEncoder.encode("newSecret123")).thenReturn("hashed-new-password");

        userService.update(2L, request(USER_EMAIL, "newSecret123", null), USER_EMAIL);

        assertThat(user.getPassword()).isEqualTo("hashed-new-password");
    }

    @Test
    void updateWithoutPasswordKeepsTheOldHash() {
        givenExistingUser(user);
        givenCurrentUser(user);
        givenNoEmailCollision();

        userService.update(2L, request(USER_EMAIL, null, null), USER_EMAIL);

        assertThat(user.getPassword()).isEqualTo("original-hash");
        verify(passwordEncoder, never()).encode(anyString());
    }

    /**
     * Reťazec zo samých medzier prejde cez {@code @Size(min = 8)} na DTO (surová dĺžka sedí),
     * takže bez kontroly {@code isBlank()} v service vrstve by sa zahashoval ako reálne heslo
     * a používateľ by si účet zamkol.
     */
    @Test
    void updateWithBlankPasswordKeepsTheOldHash() {
        givenExistingUser(user);
        givenCurrentUser(user);
        givenNoEmailCollision();

        userService.update(2L, request(USER_EMAIL, "          ", null), USER_EMAIL);

        assertThat(user.getPassword()).isEqualTo("original-hash");
        verify(passwordEncoder, never()).encode(anyString());
    }

    // --- update: rola (bezpečnostné pravidlo 1) ---------------------------------------------

    /**
     * Jadro bezpečnostného pravidla 1: keby si USER vedel cez vlastný update nastaviť rolu,
     * celá autorizácia podľa role by bola len odporúčaním. Odmietnutie je explicitné (403),
     * nie tiché ignorovanie — rovnako ako pri cudzom {@code ownerId} v úlohách (R4).
     */
    @Test
    void userCannotEscalateOwnRole() {
        givenExistingUser(user);
        givenCurrentUser(user);
        givenNoEmailCollision();

        assertThatThrownBy(() -> userService.update(2L, request(USER_EMAIL, null, Role.ADMIN), USER_EMAIL))
                .isInstanceOf(AccessDeniedException.class);

        assertThat(user.getRole()).isEqualTo(Role.USER);
    }

    @Test
    void userMayResendUnchangedRole() {
        givenExistingUser(user);
        givenCurrentUser(user);
        givenNoEmailCollision();

        // Typicky formulár, ktorý posiela späť aktuálny stav — nie je to pokus o eskaláciu,
        // takže sa nemá odmietnuť.
        UserResponse response = userService.update(2L, request(USER_EMAIL, null, Role.USER), USER_EMAIL);

        assertThat(response.role()).isEqualTo(Role.USER);
    }

    @Test
    void adminCanChangeRole() {
        givenExistingUser(user);
        givenCurrentUser(admin);
        givenNoEmailCollision();

        UserResponse response = userService.update(2L, request(USER_EMAIL, null, Role.ADMIN), ADMIN_EMAIL);

        assertThat(response.role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void userCannotUpdateForeignAccount() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(other));
        givenCurrentUser(user);

        assertThatThrownBy(() -> userService.update(3L, request(OTHER_EMAIL, null, null), USER_EMAIL))
                .isInstanceOf(AccessDeniedException.class);
    }

    // --- mazanie (R2) -----------------------------------------------------------------------

    /**
     * R2: účet s úlohami sa nemaže kaskádovo, ale končí ako 409. Dáta sa nemajú ticho strácať;
     * ADMIN má úlohy najprv preradiť. Skutočnú poistku drží FK bez {@code ON DELETE CASCADE},
     * táto kontrola je kvôli zrozumiteľnej hláške.
     */
    @Test
    void deletingUserWithTasksIsConflict() {
        givenExistingUser(user);
        givenCurrentUser(user);
        when(taskRepository.existsByOwnerId(2L)).thenReturn(true);

        assertThatThrownBy(() -> userService.delete(2L, USER_EMAIL))
                .isInstanceOf(UserHasTasksException.class);

        verify(userRepository, never()).delete(any(User.class));
    }

    @Test
    void deletingUserWithoutTasksSucceeds() {
        givenExistingUser(user);
        givenCurrentUser(user);
        when(taskRepository.existsByOwnerId(2L)).thenReturn(false);

        userService.delete(2L, USER_EMAIL);

        verify(userRepository).delete(user);
    }

    @Test
    void userCannotDeleteForeignAccount() {
        when(userRepository.findById(3L)).thenReturn(Optional.of(other));
        givenCurrentUser(user);

        assertThatThrownBy(() -> userService.delete(3L, USER_EMAIL))
                .isInstanceOf(AccessDeniedException.class);

        verify(userRepository, never()).delete(any(User.class));
    }

    // --- pomocné metódy ---------------------------------------------------------------------

    private static User user(Long id, String email, Role role) {
        User user = new User();
        user.setId(id);
        user.setFirstName("First");
        user.setSurname("Last");
        user.setEmail(email);
        user.setPassword("original-hash");
        user.setRole(role);
        return user;
    }

    private static UpdateUserRequest request(String email, String password, Role role) {
        return new UpdateUserRequest("First", "Last", email, password, role);
    }

    private void givenExistingUser(User target) {
        when(userRepository.findById(target.getId())).thenReturn(Optional.of(target));
    }

    private void givenCurrentUser(User currentUser) {
        when(userRepository.findByEmail(currentUser.getEmail())).thenReturn(Optional.of(currentUser));
    }

    private void givenNoEmailCollision() {
        when(userRepository.existsByEmailAndIdNot(anyString(), any())).thenReturn(false);
    }
}
