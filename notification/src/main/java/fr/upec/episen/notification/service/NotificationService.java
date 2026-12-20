package fr.upec.episen.notification.service;

import fr.upec.episen.notification.domain.Notification;
import fr.upec.episen.notification.event.EvenementPlanning;
import fr.upec.episen.notification.repository.NotificationRepository;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class NotificationService {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private static final DateTimeFormatter JOUR_HEURE = DateTimeFormatter.ofPattern("dd/MM 'a' HH:mm", Locale.FRANCE).withZone(PARIS);
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm", Locale.FRANCE).withZone(PARIS);

    private final NotificationRepository repository;

    public NotificationService(NotificationRepository repository) {
        this.repository = repository;
    }

    /**
     * Transforme un evenement du planning en notification pour le coach et l'enregistre.
     * Renvoie vide si l'evenement a deja ete traite (Kafka livre "au moins une fois") ou n'est pas pertinent.
     */
    @Transactional
    public Optional<Notification> enregistrer(EvenementPlanning e) {
        if (e.eventId() == null || e.coachId() == null || e.type() == null) {
            return Optional.empty();
        }
        if (repository.existsByEventId(e.eventId())) {
            return Optional.empty();
        }
        String message = message(e);
        if (message == null) {
            return Optional.empty();
        }
        Notification n = new Notification();
        n.setEventId(e.eventId());
        n.setCoachId(e.coachId());
        n.setType(e.type());
        n.setCoursId(e.coursId());
        n.setTitre(e.titre());
        n.setMessage(message);
        n.setCreeLe(Instant.now());
        return Optional.of(repository.save(n));
    }

    @Transactional(readOnly = true)
    public List<Notification> dernieres(String coachId) {
        return repository.findTop100ByCoachIdOrderByCreeLeDesc(coachId);
    }

    @Transactional
    public void marquerLue(Long id) {
        Notification n = repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Notification " + id + " introuvable"));
        n.setLue(true);
    }

    static String message(EvenementPlanning e) {
        Instant debut = e.debut() == null ? null : Instant.parse(e.debut());
        return switch (e.type()) {
            case EvenementPlanning.INSCRIPTION_CREEE -> "Nouvel inscrit au cours \"" + e.titre() + "\""
                    + (debut == null ? "" : " du " + JOUR_HEURE.format(debut))
                    + " (" + e.nbInscrits() + "/" + e.capacite() + ")";
            case EvenementPlanning.COURS_VIDE -> "Alerte : personne n'est inscrit au cours \"" + e.titre() + "\""
                    + (debut == null ? "" : " qui commence a " + HEURE.format(debut));
            default -> null;
        };
    }
}
