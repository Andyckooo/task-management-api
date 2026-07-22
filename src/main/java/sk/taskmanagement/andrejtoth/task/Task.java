package sk.taskmanagement.andrejtoth.task;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import sk.taskmanagement.andrejtoth.user.User;

/**
 * Úloha patriaca práve jednému používateľovi. Mapovanie zodpovedá changesetu
 * {@code 002-create-tasks}.
 *
 * <p>Vlastníctvo ({@link #owner}) je jediný nosič autorizačného pravidla „USER vidí len
 * svoje úlohy". Samotná entita ho ale nevyhodnocuje — kontrola patrí do service vrstvy,
 * aby bola na jednom mieste a testovateľná.
 */
@Entity
@Table(name = "tasks")
// Bez tohto listenera by @CreatedDate a @LastModifiedDate nič nevyplnili
// a insert by spadol na NOT NULL v created_at/updated_at.
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@NoArgsConstructor
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    // Jediný nepovinný stĺpec — úloha môže byť len názov.
    @Column(name = "description", length = 2000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TaskStatus status;

    // Instant (nie LocalDateTime) — stĺpec je `timestamp with time zone`, teda absolútny
    // okamih. Hodnota tak nezávisí od časovej zóny servera, ktorý zápis vykonal.
    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // LAZY zámerne: výpis úloh by pri EAGER načítaval vlastníka samostatným dopytom
    // pre každý riadok (N+1). Kde je vlastník naozaj potrebný, dotiahne ho JOIN FETCH.
    // `optional = false` zodpovedá NOT NULL na owner_id a FK fk_tasks_owner.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;
}
