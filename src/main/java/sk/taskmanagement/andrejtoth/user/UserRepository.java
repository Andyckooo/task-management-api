package sk.taskmanagement.andrejtoth.user;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Prístup k tabuľke {@code users}.
 *
 * <p>Rozhranie zámerne nemá anotáciu {@code @Repository} — Spring Data si potomkov
 * {@code JpaRepository} nájde sám cez skenovanie a proxy zabezpečí aj preklad výnimiek
 * na {@code DataAccessException}. Anotácia by nič nepridala, len naznačovala, že tu
 * vzniká vlastný bean.
 *
 * <p>Metódy sú odvodené z názvu (derived query), nie písané ako {@code @Query}. Pri takto
 * jednoduchých podmienkach je názov čitateľnejší a Spring ho overí už pri štarte kontextu:
 * preklep v názve poľa zhodí aplikáciu, nie až prvý request.
 */
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Nájde používateľa podľa emailu — email je prihlasovacie meno, takže toto je vstupný
     * bod pre {@code CustomUserDetailsService} aj pre login.
     *
     * <p>Vracia {@link Optional}, nie {@code null}: volajúci je nútený neexistenciu ošetriť.
     * Pri logine sa z prázdneho výsledku nesmie stať špecifická hláška — neexistujúci email
     * a zlé heslo musia klientovi vyzerať rovnako, inak API prezradí, ktoré účty existujú.
     *
     * <p>Porovnanie je case-sensitive, lebo {@code uk_users_email} je nad obyčajným
     * {@code varchar}. Zjednotenie na malé písmená rieši service vrstva pred zápisom aj
     * pred vyhľadaním — jedno pravidlo na jednom mieste a schéma zostáva prenositeľná.
     */
    Optional<User> findByEmail(String email);

    /**
     * Kontrola duplicity pri registrácii. Slúži len na prívetivú hlášku (409 namiesto 500) —
     * medzi týmto dopytom a insertom je race condition, ktorú vylúči až
     * {@code uk_users_email} na úrovni databázy.
     */
    boolean existsByEmail(String email);

    /**
     * To isté pri update používateľa (rozhodnutie R3): email smie kolidovať s kýmkoľvek
     * okrem upravovaného záznamu. Bez podmienky {@code IdNot} by si používateľ nedokázal
     * uložiť profil s vlastným, nezmeneným emailom.
     */
    boolean existsByEmailAndIdNot(String email, Long id);
}
