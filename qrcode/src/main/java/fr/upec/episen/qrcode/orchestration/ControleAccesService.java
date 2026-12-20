package fr.upec.episen.qrcode.orchestration;

import fr.upec.episen.qrcode.acces.Decision;
import fr.upec.episen.qrcode.acces.JournalAcces;
import fr.upec.episen.qrcode.acces.JournalAccesRepository;
import fr.upec.episen.qrcode.acces.Motif;
import fr.upec.episen.qrcode.jeton.JetonService;
import fr.upec.episen.qrcode.jeton.QrJeton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * Core "Contrôle d'accès": decides whether the door opens (use case 1).
 * <ol>
 *   <li>the QR token must be known and not expired, otherwise QR_EXPIRED;</li>
 *   <li>souscription (active subscription?) and reservation (slot in progress?) are asked
 *       IN PARALLEL, within an overall time budget;</li>
 *   <li>access is granted only if both answer yes; a failed or late call refuses access
 *       (fail-closed); a granted token is consumed (single use);</li>
 *   <li>every decision is written to journal_acces, including for an unknown token.</li>
 * </ol>
 * No database transaction is held during the remote calls (small connection pool).
 */
@Service
public class ControleAccesService {

    private static final Logger log = LoggerFactory.getLogger(ControleAccesService.class);

    private enum Reponse { OUI, NON, ERREUR }

    private final JetonService jetonService;
    private final JournalAccesRepository journal;
    private final AbonnementClient abonnementClient;
    private final ReservationClient reservationClient;
    private final ExecutorService executor;
    private final OrchestrationProperties proprietes;
    private final Clock clock;

    public ControleAccesService(JetonService jetonService, JournalAccesRepository journal,
                                AbonnementClient abonnementClient, ReservationClient reservationClient,
                                ExecutorService orchestrationExecutor, OrchestrationProperties proprietes,
                                Clock clock) {
        this.jetonService = jetonService;
        this.journal = journal;
        this.abonnementClient = abonnementClient;
        this.reservationClient = reservationClient;
        this.executor = orchestrationExecutor;
        this.proprietes = proprietes;
        this.clock = clock;
    }

    public Resultat verifier(String jeton, String salleId) {
        Instant maintenant = clock.instant();

        // (a) the token
        Optional<QrJeton> qr = jetonService.trouverValide(jeton, maintenant);
        if (qr.isEmpty()) {
            return journaliser(null, salleId, maintenant, Decision.REFUSE, Motif.QR_EXPIRED);
        }
        String usagerId = qr.get().getUsagerId();

        // (b) both questions in parallel, within one time budget
        long limite = System.nanoTime() + proprietes.acces().delaiMax().toNanos();
        CompletableFuture<Boolean> abonnement =
                lancer(() -> abonnementClient.estActif(usagerId, maintenant));
        CompletableFuture<Boolean> reservation =
                lancer(() -> reservationClient.aUneReservationEnCours(usagerId, salleId, maintenant));
        Reponse aboActif = attendre(abonnement, limite, "souscription");
        Reponse resaEnCours = attendre(reservation, limite, "reservation");

        // (c) decision: a certain "no" first (it is the real reason), then the failures
        Motif motif;
        if (aboActif == Reponse.NON) {
            motif = Motif.SUBSCRIPTION_INACTIVE;
        } else if (resaEnCours == Reponse.NON) {
            motif = Motif.NO_BOOKING;
        } else if (aboActif == Reponse.ERREUR || resaEnCours == Reponse.ERREUR) {
            motif = Motif.SERVICE_INDISPONIBLE;
        } else {
            motif = Motif.OK;
        }
        // single use: the token is consumed when the door opens (lost race -> already used)
        if (motif == Motif.OK && !jetonService.consommer(qr.get())) {
            motif = Motif.QR_EXPIRED;
        }
        Decision decision = motif == Motif.OK ? Decision.AUTORISE : Decision.REFUSE;

        // (d) always logged
        return journaliser(usagerId, salleId, maintenant, decision, motif);
    }

    private CompletableFuture<Boolean> lancer(Supplier<Boolean> appel) {
        return CompletableFuture.supplyAsync(appel, executor);
    }

    private Reponse attendre(CompletableFuture<Boolean> appel, long limiteNanos, String service) {
        try {
            long reste = Math.max(0, limiteNanos - System.nanoTime());
            return Boolean.TRUE.equals(appel.get(reste, TimeUnit.NANOSECONDS)) ? Reponse.OUI : Reponse.NON;
        } catch (TimeoutException e) {
            appel.cancel(true);
            log.warn("Access control: {} did not answer in time", service);
            return Reponse.ERREUR;
        } catch (ExecutionException e) {
            log.warn("Access control: {} failed: {}", service, e.getCause().toString());
            return Reponse.ERREUR;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Reponse.ERREUR;
        }
    }

    private Resultat journaliser(String usagerId, String salleId, Instant quand, Decision decision, Motif motif) {
        journal.save(new JournalAcces(usagerId, salleId, quand, decision, motif));
        log.info("Access {} ({}) member={} gym={}", decision, motif, usagerId, salleId);
        return new Resultat(decision, motif);
    }

    public record Resultat(Decision decision, Motif motif) {
    }
}
