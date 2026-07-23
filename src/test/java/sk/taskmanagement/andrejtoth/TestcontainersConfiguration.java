package sk.taskmanagement.andrejtoth;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * PostgreSQL pre integračné testy. {@code @ServiceConnection} z neho odvodí
 * {@code JdbcConnectionDetails}, ktoré majú prednosť pred {@code spring.datasource.*}
 * v {@code application.yml} — testy si teda URL, meno ani heslo nenastavujú ručne
 * a nedajú sa omylom napojiť na vývojovú databázu.
 *
 * <p>Kontajner je zámerne Spring {@code @Bean}, nie statické pole s
 * {@code @Testcontainers}/{@code @Container}: takto ho štartuje a zastavuje kontext, ktorý si
 * Spring medzi testovacími triedami cachuje, takže sa databáza dvíha raz za celý beh. JUnit
 * extension by ho naopak zhodila po každej testovacej triede, hoci cachovaný kontext by ho
 * ďalej používal. Preto tu nie je ani závislosť {@code testcontainers-junit-jupiter}.
 *
 * <p>Obraz sa zhoduje s {@code docker-compose.yml} — testy nemajú bežať proti inej verzii
 * databázy než vývoj a produkcia.
 */
@TestConfiguration(proxyBeanMethods = false)
class TestcontainersConfiguration {

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgresContainer() {
        return new PostgreSQLContainer("postgres:16-alpine");
    }
}
