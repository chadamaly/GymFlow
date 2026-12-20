package fr.upec.episen.reservation.provisoire;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * TEMPORARY - placeholder added for use case 1 (gym access), to be REPLACED by the real
 * planning/reservation implementation (developer B). Everything lives in this package only:
 * delete it when the real endpoint exists.
 *
 * <p>The one thing use case 1 needs is the contract of {@link #enCours}:
 * {@code GET /reservations/en-cours?usagerId=&salleId=&instant=} -> {@code {"reservee": true|false}}
 * (usagerId = Keycloak "sub", instant = ISO-8601 UTC). It is called by qrcode at
 * http://reservation:8080 (ReservationClient, mode http).
 *
 * <p>Bookings are kept IN MEMORY (lost on restart, single replica only) and the routes are not
 * authenticated: demo only. Public URL: /api/reservation/... (Kong strips the prefix).
 */
@RestController
public class ReservationProvisoireController {

    /** A booked slot lasts one hour (subject: free access, class, rehabilitation, physiotherapy). */
    static final Duration DUREE_CRENEAU = Duration.ofHours(1);

    private final List<Creneau> creneaux = new CopyOnWriteArrayList<>();

    /** Contract used by qrcode: does this member have a slot in progress in this gym? */
    @GetMapping("/reservations/en-cours")
    public EnCoursReponse enCours(@RequestParam String usagerId,
                                  @RequestParam String salleId,
                                  @RequestParam(required = false)
                                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant instant) {
        Instant quand = instant != null ? instant : Instant.now();
        boolean reservee = creneaux.stream().anyMatch(c ->
                c.usagerId().equals(usagerId) && c.salleId().equals(salleId) && c.couvre(quand));
        return new EnCoursReponse(reservee);
    }

    /** Demo: books a one-hour slot (starts now if {@code debut} is missing). */
    @PostMapping("/reservations/provisoires")
    @ResponseStatus(HttpStatus.CREATED)
    public Creneau reserver(@RequestBody NouveauCreneau demande) {
        if (isBlank(demande.usagerId()) || isBlank(demande.salleId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "usagerId and salleId are required");
        }
        Instant debut = demande.debut() != null ? demande.debut() : Instant.now();
        String type = isBlank(demande.type()) ? "ACCES_LIBRE" : demande.type();
        Creneau creneau = new Creneau(UUID.randomUUID(), demande.usagerId(), demande.salleId(),
                type, debut, debut.plus(DUREE_CRENEAU));
        creneaux.add(creneau);
        return creneau;
    }

    /** Demo: lists the temporary bookings. */
    @GetMapping("/reservations/provisoires")
    public List<Creneau> lister() {
        return List.copyOf(creneaux);
    }

    /** Demo: removes every temporary booking. */
    @DeleteMapping("/reservations/provisoires")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void vider() {
        creneaux.clear();
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }

    public record EnCoursReponse(boolean reservee) {
    }

    /** @param type ACCES_LIBRE, COURS, REHABILITATION or REEDUCATION (free text here) */
    public record NouveauCreneau(String usagerId, String salleId, String type, Instant debut) {
    }

    public record Creneau(UUID id, String usagerId, String salleId, String type, Instant debut, Instant fin) {
        /** In progress at {@code instant}: debut included, fin excluded. */
        boolean couvre(Instant instant) {
            return !instant.isBefore(debut) && instant.isBefore(fin);
        }
    }
}
