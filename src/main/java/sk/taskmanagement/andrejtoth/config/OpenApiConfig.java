package sk.taskmanagement.andrejtoth.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI / Swagger UI konfigurácia.
 *
 * <p>Definuje jednu bezpečnostnú schému {@code bearerAuth} (HTTP bearer, formát JWT). Vďaka
 * nej Swagger UI zobrazí tlačidlo „Authorize", token vloží do hlavičky
 * {@code Authorization: Bearer …} a chránené endpointy sa dajú volať priamo z UI.
 *
 * <p>Schéma je tu len <em>zadefinovaná</em>. Požiadavku na ňu nesie {@code @SecurityRequirement}
 * na úrovni {@code UserController} a {@code TaskController} — nie globálne. Tým pádom verejné
 * {@code /api/auth/**} endpointy zostanú v dokumentácii bez zámku, presne ako sú bez tokenu
 * dostupné aj v {@code SecurityConfig}. Globálna požiadavka by na ne vešala zavádzajúci zámok.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(
                title = "Task Management API",
                version = "v1",
                description = "REST API pre správu úloh s JWT autentifikáciou a autorizáciou podľa vlastníctva."
        )
)
@SecurityScheme(
        name = "bearerAuth",
        type = SecuritySchemeType.HTTP,
        scheme = "bearer",
        bearerFormat = "JWT",
        description = "JWT z `POST /api/auth/login`. Vlož samotný token, bez prefixu `Bearer`."
)
public class OpenApiConfig {
}
