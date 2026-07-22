package sk.taskmanagement.andrejtoth.auth;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
 * Biznis logika pre {@code POST /api/auth/register} a {@code POST /api/auth/login}.
 *
 * <p>Zámerne nezávisí od budúceho {@code UserService} (fáza 4, commit 15) — ten v tejto fáze
 * ešte neexistuje a čakať naň by znamenalo predbiehať plán. Pracuje priamo s
 * {@link UserRepository}; keď vo fáze 4 vznikne plnohodnotný CRUD nad používateľmi, prípadné
 * zdieľanie kódu je vecou tej fázy, nie tejto.
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuthenticationManager authenticationManager,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    /**
     * Rola je vždy {@link Role#USER} — registráciou sa nedá stať adminom (bezpečnostné
     * pravidlo 1). Email sa normalizuje na malé písmená pred kontrolou aj pred zápisom, lebo
     * {@code uk_users_email} je nad obyčajným {@code varchar} (case-sensitive) — inak by
     * `Ada@firma.sk` a `ada@firma.sk` boli dva rôzne účty.
     */
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String email = request.email().toLowerCase();
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateEmailException("Email is already registered");
        }

        User user = new User();
        user.setFirstName(request.firstName());
        user.setSurname(request.surname());
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(Role.USER);

        User saved = userRepository.save(user);

        return new RegisterResponse(saved.getId(), saved.getFirstName(), saved.getSurname(), saved.getEmail(), saved.getRole());
    }

    /**
     * Overenie hesla ide výhradne cez {@link AuthenticationManager} (teda
     * {@code DaoAuthenticationProvider} + BCrypt), nikdy nie manuálnym porovnaním. Zlé heslo aj
     * neexistujúci email skončia rovnako ako {@link org.springframework.security.core.AuthenticationException}
     * a nechajú sa prebublať do {@code GlobalExceptionHandler} — ten im dá jednotnú hlášku
     * (bezpečnostné pravidlo 8), takže tu nie je čo dodatočne ošetrovať.
     */
    public LoginResponse login(LoginRequest request) {
        String email = request.email().toLowerCase();

        authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password())
        );

        // Autentifikácia prešla, takže používateľ s týmto emailom existuje — findByEmail tu
        // slúži len na získanie Role pre claim v tokene, nie na opätovné overenie hesla.
        User user = userRepository.findByEmail(email).orElseThrow();

        String token = jwtService.generateToken(user.getEmail(), user.getRole());
        return new LoginResponse(token, jwtService.getExpirationSeconds(), user.getRole());
    }
}
