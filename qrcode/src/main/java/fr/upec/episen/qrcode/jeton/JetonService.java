package fr.upec.episen.qrcode.jeton;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

/**
 * Issues and checks QR-code tokens.
 * A token is 128 random bits (SecureRandom), encoded in base64url (22 characters).
 * Only its SHA-256 fingerprint is stored: the 3+ replicas share the table, so any pod
 * can check a token issued by another one, without a shared signing key.
 */
@Service
public class JetonService {

    private static final Logger log = LoggerFactory.getLogger(JetonService.class);
    private static final Base64.Encoder BASE64URL = Base64.getUrlEncoder().withoutPadding();

    private final SecureRandom random = new SecureRandom();
    private final QrJetonRepository repository;
    private final QrProperties proprietes;
    private final Clock clock;

    public JetonService(QrJetonRepository repository, QrProperties proprietes, Clock clock) {
        this.repository = repository;
        this.proprietes = proprietes;
        this.clock = clock;
    }

    /** New token for this member; the clear value is returned once and never stored. */
    public JetonEmis emettre(String usagerId) {
        byte[] octets = new byte[16];   // 128 bits
        random.nextBytes(octets);
        String jeton = BASE64URL.encodeToString(octets);

        Instant maintenant = clock.instant();
        Instant expireLe = maintenant.plus(proprietes.dureeVie());
        repository.save(new QrJeton(usagerId, Empreintes.sha256(jeton), maintenant, expireLe));
        return new JetonEmis(jeton, expireLe);
    }

    /** The stored token matching this clear value, if it exists and has not expired at {@code instant}. */
    public Optional<QrJeton> trouverValide(String jeton, Instant instant) {
        return repository.findByEmpreinte(Empreintes.sha256(jeton))
                .filter(j -> j.estValideA(instant));
    }

    /**
     * Consumes a token after a granted access: a QR code opens the door only once.
     * The DELETE is atomic: if two scans of the same token race, only one gets {@code true}.
     */
    public boolean consommer(QrJeton jeton) {
        return repository.supprimerParId(jeton.getId()) == 1;
    }

    /**
     * Deletes expired tokens. Runs on every replica: the DELETE is idempotent,
     * so running it on several pods at the same time is harmless.
     */
    @Scheduled(fixedDelayString = "${gymflow.qr.purge-intervalle-ms:60000}",
               initialDelayString = "${gymflow.qr.purge-intervalle-ms:60000}")
    public int purgerExpires() {
        int supprimes = repository.supprimerExpiresAvant(clock.instant());
        if (supprimes > 0) {
            log.info("Purge: {} expired QR token(s) deleted", supprimes);
        }
        return supprimes;
    }

    public record JetonEmis(String jeton, Instant expireLe) {
    }
}
