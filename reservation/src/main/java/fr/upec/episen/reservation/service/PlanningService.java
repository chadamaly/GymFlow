package fr.upec.episen.reservation.service;

import fr.upec.episen.reservation.domain.Cours;
import fr.upec.episen.reservation.domain.Inscription;
import fr.upec.episen.reservation.event.EvenementPlanning;
import fr.upec.episen.reservation.repository.CoursRepository;
import fr.upec.episen.reservation.repository.InscriptionRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Agenda des coachs, inscriptions des usagers et alerte des cours vides. */
@Service
public class PlanningService {

    private static final Logger log = LoggerFactory.getLogger(PlanningService.class);

    private final CoursRepository cours;
    private final InscriptionRepository inscriptions;
    private final ApplicationEventPublisher evenements;
    private final Clock clock;
    private final Duration delaiAlerte;

    public PlanningService(CoursRepository cours, InscriptionRepository inscriptions,
                           ApplicationEventPublisher evenements, Clock clock,
                           @Value("${planning.alerte.avant:PT2H}") Duration delaiAlerte) {
        this.cours = cours;
        this.inscriptions = inscriptions;
        this.evenements = evenements;
        this.clock = clock;
        this.delaiAlerte = delaiAlerte;
    }

    /** Le coach prevoit un cours dans son agenda. */
    @Transactional
    public Cours planifier(String coachId, String titre, String salleId, Instant debut, int capacite) {
        if (!debut.isAfter(clock.instant())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le cours doit commencer dans le futur");
        }
        Cours c = new Cours();
        c.setCoachId(coachId);
        c.setTitre(titre);
        c.setSalleId(salleId);
        c.setDebut(debut);
        c.setCapacite(capacite);
        return cours.save(c);
    }

    @Transactional(readOnly = true)
    public List<Cours> agenda(String coachId) {
        return cours.findByCoachIdOrderByDebut(coachId);
    }

    @Transactional(readOnly = true)
    public Cours trouver(Long coursId) {
        return cours.findById(coursId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cours " + coursId + " introuvable"));
    }

    @Transactional(readOnly = true)
    public long nbInscrits(Long coursId) {
        return inscriptions.countByCoursId(coursId);
    }

    @Transactional(readOnly = true)
    public List<Inscription> inscriptionsDuCours(Long coursId) {
        trouver(coursId);
        return inscriptions.findByCoursIdOrderByCreeLe(coursId);
    }

    /** Inscrit un usager et publie INSCRIPTION_CREEE (envoye apres le commit). */
    @Transactional
    public Inscription inscrire(Long coursId, String usagerId) {
        Cours c = trouver(coursId);
        Instant maintenant = clock.instant();
        if (!c.getDebut().isAfter(maintenant)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Le cours a deja commence");
        }
        if (inscriptions.existsByCoursIdAndUsagerId(coursId, usagerId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Usager deja inscrit a ce cours");
        }
        long deja = inscriptions.countByCoursId(coursId);
        if (deja >= c.getCapacite()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cours complet");
        }

        Inscription i = new Inscription();
        i.setCoursId(coursId);
        i.setUsagerId(usagerId);
        i.setCreeLe(maintenant);
        i = inscriptions.save(i);

        evenements.publishEvent(evenement(EvenementPlanning.INSCRIPTION_CREEE, c, usagerId, (int) deja + 1, maintenant));
        return i;
    }

    /**
     * Cherche les cours qui commencent dans moins de {@code planning.alerte.avant} (2 h) sans aucun inscrit
     * et publie COURS_VIDE, une seule fois par cours. Renvoie le nombre d'alertes publiees.
     */
    @Transactional
    public int alerterCoursVides() {
        Instant maintenant = clock.instant();
        int envoyees = 0;
        for (Cours c : cours.findCoursVidesAAlerter(maintenant, maintenant.plus(delaiAlerte))) {
            if (cours.marquerAlerteEnvoyee(c.getId()) == 1) {
                evenements.publishEvent(evenement(EvenementPlanning.COURS_VIDE, c, null, 0, maintenant));
                envoyees++;
                log.info("Cours vide {} ({}) a {} : alerte pour le coach {}", c.getId(), c.getTitre(), c.getDebut(), c.getCoachId());
            }
        }
        return envoyees;
    }

    private EvenementPlanning evenement(String type, Cours c, String usagerId, int nbInscrits, Instant maintenant) {
        return new EvenementPlanning(UUID.randomUUID().toString(), type, c.getId(), c.getCoachId(), c.getTitre(),
                c.getDebut().toString(), usagerId, nbInscrits, c.getCapacite(), maintenant.toString());
    }
}
