package sk.taskmanagement.andrejtoth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import sk.taskmanagement.andrejtoth.security.CustomUserDetailsService;
import sk.taskmanagement.andrejtoth.security.JwtAuthenticationFilter;
import sk.taskmanagement.andrejtoth.security.RestAccessDeniedHandler;
import sk.taskmanagement.andrejtoth.security.RestAuthenticationEntryPoint;

/**
 * Bezpečnostná konfigurácia API: stateless, bez CSRF (žiadna session, ktorú by bolo treba
 * chrániť), autorizácia cez JWT.
 *
 * <p>Verejné sú {@code /api/auth/**} (login, registrácia) a OpenAPI dokumentácia
 * ({@code /swagger-ui/**}, {@code /v3/api-docs/**}) — všetko ostatné vyžaduje platný token.
 * Swagger UI je zámerne bez tokenu, aby sa cezeň dal token vôbec získať; samotné API endpointy
 * v ňom naďalej vyžadujú autorizáciu. {@link JwtAuthenticationFilter} beží pred
 * {@code UsernamePasswordAuthenticationFilter}, aby bol {@code SecurityContext} naplnený
 * skôr, než by prípadný (tu nepoužitý) form-login filter čokoľvek riešil.
 *
 * <p>{@code @EnableMethodSecurity} zapína {@code @PreAuthorize} pre kontroly podľa roly na
 * controlleroch (fáza 4/5) — autorizácia podľa vlastníctva zostáva v service vrstve
 * (CLAUDE.md, bezpečnostné pravidlo 5), sem nepatrí.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            RestAuthenticationEntryPoint restAuthenticationEntryPoint,
            RestAccessDeniedHandler restAccessDeniedHandler
    ) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers("/api/auth/**").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .anyRequest().authenticated())
                .exceptionHandling(handling -> handling
                        .authenticationEntryPoint(restAuthenticationEntryPoint)
                        .accessDeniedHandler(restAccessDeniedHandler))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Explicitne zostavený {@code DaoAuthenticationProvider} (nie auto-konfigurovaný cez
     * jediný bean {@code UserDetailsService}/{@code PasswordEncoder}) — jednoznačne viditeľné
     * prepojenie na {@link CustomUserDetailsService}, bez spoliehania sa na to, čo si Boot
     * odvodí sám.
     */
    @Bean
    AuthenticationManager authenticationManager(
            CustomUserDetailsService userDetailsService,
            PasswordEncoder passwordEncoder
    ) {
        var provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        return new ProviderManager(provider);
    }
}
