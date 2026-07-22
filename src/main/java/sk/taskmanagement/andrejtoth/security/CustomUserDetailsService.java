package sk.taskmanagement.andrejtoth.security;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import sk.taskmanagement.andrejtoth.user.UserRepository;

/**
 * Lookup pre {@code DaoAuthenticationProvider} pri logine — mimo neho sa nepoužíva.
 *
 * <p>{@link JwtAuthenticationFilter}, ktorý autentifikuje všetky ostatné requesty, si
 * email a rolu prečíta priamo z tokenu a túto triedu (teda ani databázu) nevolá. Tá tu
 * teda slúži len na overenie hesla pri {@code POST /api/auth/login}.
 *
 * <p>Chýbajúci email vyhadzuje {@link UsernameNotFoundException} s vlastnou hláškou, tú ale
 * klient nikdy neuvidí: {@code DaoAuthenticationProvider} má defaultne
 * {@code hideUserNotFoundExceptions = true} a prekladá ju na rovnakú
 * {@code BadCredentialsException} ako zlé heslo (bezpečnostné pravidlo 8).
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        var user = userRepository.findByEmail(email)
                .orElseThrow(() -> new UsernameNotFoundException("No user with email " + email));

        return User.withUsername(user.getEmail())
                .password(user.getPassword())
                .authorities("ROLE_" + user.getRole().name())
                .build();
    }
}
