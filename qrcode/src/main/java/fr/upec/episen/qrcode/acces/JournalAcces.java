package fr.upec.episen.qrcode.acces;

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

/** One access decision taken at a scanner (table created by Flyway: V1__jeton_et_journal.sql). */
@Entity
@Table(name = "journal_acces")
public class JournalAcces {

    @Id
    private UUID id;

    /** Null when the token was unknown: we do not know who presented it. */
    @Column(name = "usager_id", length = 64)
    private String usagerId;

    @Column(name = "salle_id", nullable = false, length = 64)
    private String salleId;

    @Column(nullable = false)
    private Instant horodatage;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 10)
    private Decision decision;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 40)
    private Motif motif;

    protected JournalAcces() {
        // for JPA
    }

    public JournalAcces(String usagerId, String salleId, Instant horodatage, Decision decision, Motif motif) {
        this.id = UUID.randomUUID();
        this.usagerId = usagerId;
        this.salleId = salleId;
        this.horodatage = horodatage;
        this.decision = decision;
        this.motif = motif;
    }

    public UUID getId() { return id; }
    public String getUsagerId() { return usagerId; }
    public String getSalleId() { return salleId; }
    public Instant getHorodatage() { return horodatage; }
    public Decision getDecision() { return decision; }
    public Motif getMotif() { return motif; }
}
