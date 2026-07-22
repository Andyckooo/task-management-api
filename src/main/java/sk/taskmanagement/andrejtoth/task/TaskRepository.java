package sk.taskmanagement.andrejtoth.task;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Prístup k tabuľke {@code tasks}.
 *
 * <p>Okrem {@code JpaRepository} rozširuje aj {@link JpaSpecificationExecutor}. Výpis úloh
 * kombinuje niekoľko nezávislých podmienok (vlastník, status, hľadanie v názve) a každá je
 * voliteľná — pri odvodených názvoch metód by to znamenalo kombinatorickú explóziu typu
 * {@code findByOwnerIdAndStatusAndTitleContainingIgnoreCase}. {@code Specification} skladá
 * podmienky za behu do jedného dopytu a rovno spolupracuje s {@code Pageable}.
 *
 * <p>Dôležité: obmedzenie „USER vidí len svoje úlohy" sa do specification pridáva
 * v service vrstve podľa prihláseného používateľa. Nikdy nesmie prísť ako parameter
 * z requestu — inak by si klient vypýtal cudzie dáta jednoduchou zmenou query stringu.
 */
public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    /**
     * Má daný používateľ aspoň jednu úlohu? Podklad pre rozhodnutie R2: mazanie takého
     * používateľa končí ako 409 Conflict, nie kaskádovým zmazaním jeho úloh.
     *
     * <p>Kontrola v aplikácii je tu kvôli zrozumiteľnej hláške. Skutočnú poistku drží
     * {@code fk_tasks_owner} s {@code ON DELETE RESTRICT} — bez nej by súbeh dvoch
     * požiadaviek dokázal medzi kontrolou a delete-om úlohu doplniť.
     *
     * <p>Spring Data preloží {@code OwnerId} na cestu {@code owner.id}, takže dopyt sa pýta
     * priamo na stĺpec {@code owner_id} (krytý indexom {@code idx_tasks_owner_id})
     * a nenačítava celú entitu vlastníka.
     */
    boolean existsByOwnerId(Long ownerId);
}
