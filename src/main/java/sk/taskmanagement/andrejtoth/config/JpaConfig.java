package sk.taskmanagement.andrejtoth.config;

import java.time.Instant;
import java.util.Optional;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Zapína JPA auditing, teda automatické vyplnenie {@code @CreatedDate} a
 * {@code @LastModifiedDate} pri ukladaní entity.
 *
 * <p>Auditing je zámerne konfigurácia, nie kód v entite: {@code created_at} a
 * {@code updated_at} sa tak nedajú omylom nastaviť z requestu a hodnota vzniká
 * na jednom mieste pre všetky entity.
 */
@Configuration
@EnableJpaAuditing(dateTimeProviderRef = "auditingDateTimeProvider")
public class JpaConfig {

    /**
     * Vlastný provider namiesto default {@code CurrentDateTimeProvider}. Ten vracia
     * {@code LocalDateTime.now()} a Spring Data ho na {@code Instant} prevádza cez
     * {@code atZone(ZoneId.systemDefault())}. V hodine, keď sa posúva letný čas späť,
     * je taký lokálny čas nejednoznačný a prevod vyberie skorší offset — audit stopa
     * by bola o hodinu vedľa. {@code Instant.now()} žiadnu zónu nerieši.
     */
    @Bean
    DateTimeProvider auditingDateTimeProvider() {
        return () -> Optional.of(Instant.now());
    }
}
