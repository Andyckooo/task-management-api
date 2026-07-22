package sk.taskmanagement.andrejtoth.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Autentifikuje request podľa {@code Authorization: Bearer <token>} — jediná cesta, ako sa
 * do {@code SecurityContext} dostane prihlásený používateľ mimo loginu samotného.
 *
 * <p>Email aj rola sa berú priamo z overených claimov tokenu, nie cez
 * {@link CustomUserDetailsService}: token je stateless nosič identity, takže ho nemá zmysel
 * pri každom requeste overovať znova voči databáze (viď {@link JwtService}).
 *
 * <p>Chýbajúci/nečitateľný/expirovaný token sa tu ticho ignoruje (request pokračuje
 * neautentifikovaný) — 401 z toho spraví až {@code AuthorizationFilter} nižšie v reťazci,
 * keď narazí na endpoint vyžadujúci prihlásenie, cez {@link RestAuthenticationEntryPoint}.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (header != null && header.startsWith(BEARER_PREFIX)
                && SecurityContextHolder.getContext().getAuthentication() == null) {
            String token = header.substring(BEARER_PREFIX.length());
            try {
                var claims = jwtService.parseClaims(token);
                String email = claims.getSubject();
                String role = claims.get("role", String.class);

                var authorities = AuthorityUtils.createAuthorityList("ROLE_" + role);
                var authentication = new UsernamePasswordAuthenticationToken(email, null, authorities);
                authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (JwtException | IllegalArgumentException e) {
                // Neplatný/expirovaný token: request ide ďalej neautentifikovaný.
            }
        }

        filterChain.doFilter(request, response);
    }
}
