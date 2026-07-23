package sk.taskmanagement.andrejtoth.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.lang.reflect.RecordComponent;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import sk.taskmanagement.andrejtoth.auth.dto.LoginRequest;
import sk.taskmanagement.andrejtoth.auth.dto.LoginResponse;
import sk.taskmanagement.andrejtoth.auth.dto.RegisterRequest;
import sk.taskmanagement.andrejtoth.auth.dto.RegisterResponse;
import sk.taskmanagement.andrejtoth.common.error.DuplicateEmailException;
import sk.taskmanagement.andrejtoth.security.JwtService;
import sk.taskmanagement.andrejtoth.user.Role;
import sk.taskmanagement.andrejtoth.user.User;
import sk.taskmanagement.andrejtoth.user.UserRepository;

/**
 * Registrácia a login. Patrí sem najmä bezpečnostné pravidlo 1 (registráciou sa nikto nesmie
 * stať adminom) a normalizácia emailu, ktorá drží pohromade registráciu, login aj update —
 * kolízia veľkosti písmen by inak vyrobila dva účty a znemožnila prihlásenie.
 *
 * <p>Že neúspešný login vracia rovnakú hlášku pre neexistujúci email aj zlé heslo
 * (bezpečnostné pravidlo 8), tu overiť nejde: hlášku skladá až {@code GlobalExceptionHandler}
 * z výnimky, ktorú {@code AuthService} len prepustí. Pokrýva to integračný test cez HTTP.
 */
@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(userRepository, passwordEncoder, authenticationManager, jwtService);
    }

    // --- registrácia ------------------------------------------------------------------------

    /**
     * Bezpečnostné pravidlo 1. {@code RegisterRequest} pole {@code role} vôbec nemá, takže si ju
     * klient nemá ako pýtať — test fixuje aj to, že ju service priraďuje sám a nečíta odnikiaľ
     * z requestu.
     */
    @Test
    void registrationAlwaysAssignsUserRole() {
        when(userRepository.existsByEmail("new@example.test")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed");
        givenSaveReturnsArgument();

        RegisterResponse response = authService.register(
                new RegisterRequest("Jana", "Novakova", "new@example.test", "secret123"));

        assertThat(response.role()).isEqualTo(Role.USER);
        assertThat(savedUser().getRole()).isEqualTo(Role.USER);
        // Celá množina polí, nie len neprítomnosť názvu "role" — pole ako `requestedRole`
        // by cez užšiu kontrolu prešlo a verejná registrácia by sa stala cestou k adminovi.
        assertThat(RegisterRequest.class.getRecordComponents())
                .extracting(RecordComponent::getName)
                .containsExactly("firstName", "surname", "email", "password");
    }

    @Test
    void registrationNormalizesEmailToLowercase() {
        when(userRepository.existsByEmail("jana@example.test")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed");
        givenSaveReturnsArgument();

        RegisterResponse response = authService.register(
                new RegisterRequest("Jana", "Novakova", "Jana@Example.TEST", "secret123"));

        // Kontrola duplicity aj zápis musia bežať nad tou istou (malou) podobou emailu —
        // inak by `Jana@...` prešlo cez existsByEmail a vzniklo by druhé konto.
        assertThat(response.email()).isEqualTo("jana@example.test");
        assertThat(savedUser().getEmail()).isEqualTo("jana@example.test");
    }

    @Test
    void registrationStoresHashedPasswordOnly() {
        when(userRepository.existsByEmail("new@example.test")).thenReturn(false);
        when(passwordEncoder.encode("secret123")).thenReturn("hashed");
        givenSaveReturnsArgument();

        authService.register(new RegisterRequest("Jana", "Novakova", "new@example.test", "secret123"));

        assertThat(savedUser().getPassword()).isEqualTo("hashed").isNotEqualTo("secret123");
        // Bezpečnostné pravidlo 2: heslo (ani hash) nesmie opustiť API v odpovedi.
        assertThat(RegisterResponse.class.getRecordComponents())
                .extracting(RecordComponent::getName)
                .containsExactly("id", "firstName", "surname", "email", "role");
    }

    @Test
    void registrationWithDuplicateEmailIsConflict() {
        when(userRepository.existsByEmail("taken@example.test")).thenReturn(true);

        assertThatThrownBy(() -> authService.register(
                new RegisterRequest("Jana", "Novakova", "taken@example.test", "secret123")))
                .isInstanceOf(DuplicateEmailException.class);

        verify(userRepository, never()).save(any(User.class));
    }

    // --- login ------------------------------------------------------------------------------

    @Test
    void loginReturnsTokenForVerifiedCredentials() {
        User user = user("jana@example.test", Role.USER);
        when(userRepository.findByEmail("jana@example.test")).thenReturn(Optional.of(user));
        when(jwtService.generateToken("jana@example.test", Role.USER)).thenReturn("signed-token");
        when(jwtService.getExpirationSeconds()).thenReturn(3600L);

        LoginResponse response = authService.login(new LoginRequest("jana@example.test", "secret123"));

        assertThat(response.token()).isEqualTo("signed-token");
        assertThat(response.expiresIn()).isEqualTo(3600L);
        assertThat(response.role()).isEqualTo(Role.USER);
    }

    /**
     * Heslo sa nikdy neporovnáva ručne — overenie ide výhradne cez {@code AuthenticationManager}
     * (teda {@code DaoAuthenticationProvider} + BCrypt). Test to fixuje: bez volania
     * {@code authenticate} by sa dalo prihlásiť na akékoľvek heslo.
     */
    @Test
    void loginVerifiesCredentialsThroughAuthenticationManager() {
        User user = user("jana@example.test", Role.USER);
        when(userRepository.findByEmail("jana@example.test")).thenReturn(Optional.of(user));
        when(jwtService.generateToken("jana@example.test", Role.USER)).thenReturn("signed-token");

        authService.login(new LoginRequest("Jana@Example.TEST", "secret123"));

        ArgumentCaptor<Authentication> captor = ArgumentCaptor.forClass(Authentication.class);
        verify(authenticationManager).authenticate(captor.capture());
        // Aj login normalizuje email, inak by sa účet založený malými písmenami nedal
        // prihlásiť inou veľkosťou písmen (findByEmail je case-sensitive).
        assertThat(captor.getValue().getName()).isEqualTo("jana@example.test");
        assertThat(captor.getValue().getCredentials()).isEqualTo("secret123");
    }

    @Test
    void loginWithBadCredentialsDoesNotIssueToken() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("jana@example.test", "wrong")))
                .isInstanceOf(BadCredentialsException.class);

        verify(jwtService, never()).generateToken(any(), any());
    }

    // --- pomocné metódy ---------------------------------------------------------------------

    private static User user(String email, Role role) {
        User user = new User();
        user.setId(1L);
        user.setFirstName("Jana");
        user.setSurname("Novakova");
        user.setEmail(email);
        user.setPassword("hashed");
        user.setRole(role);
        return user;
    }

    private void givenSaveReturnsArgument() {
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private User savedUser() {
        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        return captor.getValue();
    }
}
