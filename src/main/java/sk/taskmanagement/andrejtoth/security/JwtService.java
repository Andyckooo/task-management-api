package sk.taskmanagement.andrejtoth.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.stereotype.Service;
import sk.taskmanagement.andrejtoth.user.Role;

/**
 * Vydávanie a parsovanie JWT. Subject tokenu je email, jediný vlastný claim je {@code role}.
 *
 * <p>Token je zámerne samonosný: {@link sk.taskmanagement.andrejtoth.security.JwtAuthenticationFilter}
 * si z neho email aj rolu prečíta priamo, bez ďalšieho dopytu do databázy pri každom requeste —
 * to je zmysel „stateless" JWT. Cena je, že zmena roly sa prejaví až po ďalšom prihlásení
 * (existujúci token nesie starú rolu do svojej expirácie); pri stavovej session by to bolo
 * okamžité, ale to by znamenalo držať prihlásenie na serveri.
 */
@Service
public class JwtService {

    private final JwtProperties properties;
    private final SecretKey key;

    public JwtService(JwtProperties properties) {
        this.properties = properties;
        this.key = Keys.hmacShaKeyFor(properties.secret().getBytes(StandardCharsets.UTF_8));
    }

    public String generateToken(String email, Role role) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(email)
                .claim("role", role.name())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(properties.expiration())))
                .signWith(key)
                .compact();
    }

    public long getExpirationSeconds() {
        return properties.expiration().toSeconds();
    }

    /**
     * Overí podpis aj expiráciu a vráti claims. Vyhadzuje {@link io.jsonwebtoken.JwtException}
     * (napr. {@code ExpiredJwtException}, {@code SignatureException}) alebo
     * {@link IllegalArgumentException} pre prázdny/nečitateľný token — volajúci
     * ({@code JwtAuthenticationFilter}) si ich chytá sám, aby chýbajúci/expirovaný token
     * neskončil ako 500, ale ako neautentifikovaný request.
     */
    public Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
