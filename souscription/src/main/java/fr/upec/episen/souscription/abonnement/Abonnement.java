package fr.upec.episen.souscription.abonnement;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.UUID;

/** Subscription of a member (table created by Flyway: V1__abonnement.sql). */
@Entity
@Table(name = "abonnement")
public class Abonnement {

    @Id
    private UUID id;

    /** "sub" claim of the member's Keycloak token. */
    @Column(name = "usager_id", nullable = false, length = 64)
    private String usagerId;

    @Column(nullable = false, length = 50)
    private String formule;

    @Column(name = "date_debut", nullable = false)
    private Instant dateDebut;

    @Column(name = "date_fin", nullable = false)
    private Instant dateFin;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private StatutAbonnement statut;

    @Column(name = "cree_le", nullable = false, insertable = false, updatable = false)
    private Instant creeLe;

    protected Abonnement() {
        // for JPA
    }

    public Abonnement(String usagerId, String formule, Instant dateDebut, Instant dateFin) {
        this.id = UUID.randomUUID();
        this.usagerId = usagerId;
        this.formule = formule;
        this.dateDebut = dateDebut;
        this.dateFin = dateFin;
        this.statut = StatutAbonnement.ACTIF;
    }

    /** Active at {@code instant}: status ACTIF and instant inside [dateDebut, dateFin). */
    public boolean estActifA(Instant instant) {
        return statut == StatutAbonnement.ACTIF
                && !instant.isBefore(dateDebut)
                && instant.isBefore(dateFin);
    }

    public void suspendre() { this.statut = StatutAbonnement.SUSPENDU; }

    public void resilier() { this.statut = StatutAbonnement.RESILIE; }

    public UUID getId() { return id; }
    public String getUsagerId() { return usagerId; }
    public String getFormule() { return formule; }
    public Instant getDateDebut() { return dateDebut; }
    public Instant getDateFin() { return dateFin; }
    public StatutAbonnement getStatut() { return statut; }
    public Instant getCreeLe() { return creeLe; }
}
