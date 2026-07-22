package sk.taskmanagement.andrejtoth.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Väzba na {@code app.jwt.*} v {@code application.yml}, ktoré sú tam len tenkým prekladom
 * env premenných {@code JWT_SECRET} / {@code JWT_EXPIRATION}.
 *
 * <p>{@code @Validated} + {@code @NotBlank} na secrete je zámerný fail-fast: prázdny
 * {@code JWT_SECRET} zhodí štart aplikácie hneď (v Dockeri aj natívne) s jasnou hláškou,
 * namiesto toho, aby sa nepodpísateľný token zistil až pri prvom pokuse o login.
 */
@ConfigurationProperties(prefix = "app.jwt")
@Validated
public record JwtProperties(

        @NotBlank(message = "app.jwt.secret (env JWT_SECRET) must not be blank")
        String secret,

        @NotNull
        Duration expiration
) {
}
