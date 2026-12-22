package fr.upec.episen.qrcode.jeton;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * QR-code token issued to a member (table created by Flyway: V1__jeton_et_journal.sql).
 * Only the SHA-256 fingerprint of the token is stored, never the token itself.
 */
@Entity
@Table(name = "qr_jeton")
public class QrJeton {

    @Id
    private UUID id;

    @Column(name = "usager_id", nullable = false, length = 64)
    private String usagerId;

    @Column(nullable = false, length = 64, unique = true)
    private String empreinte;

    @Column(name = "emis_le", nullable = false)
    private Instant emisLe;

    @Column(name = "expire_le", nullable = false)
    private Instant expireLe;

    protected QrJeton() {
        // for JPA
    }

    public QrJeton(String usagerId, String empreinte, Instant emisLe, Instant expireLe) {
        this.id = UUID.randomUUID();
        this.usagerId = usagerId;
        this.empreinte = empreinte;
        this.emisLe = emisLe;
        this.expireLe = expireLe;
    }

    public boolean estValideA(Instant instant) {
        return instant.isBefore(expireLe);
    }

    public UUID getId() { return id; }
    public String getUsagerId() { return usagerId; }
    public String getEmpreinte() { return empreinte; }
    public Instant getEmisLe() { return emisLe; }
    public Instant getExpireLe() { return expireLe; }
}
