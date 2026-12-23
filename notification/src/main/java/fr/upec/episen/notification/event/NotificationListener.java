package fr.upec.episen.notification.event;

import fr.upec.episen.notification.domain.Notification;
import fr.upec.episen.notification.service.NotificationService;
import fr.upec.episen.notification.web.NotificationController.NotificationDto;
import fr.upec.episen.notification.ws.CoachSessions;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lit le topic {@code gymflow.inscriptions}, enregistre la notification puis la pousse au coach par WebSocket.
 * Si le coach n'est pas connecte, la notification reste disponible via GET /notifications?coachId=...
 */
@Component
public class NotificationListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

    private final NotificationService service;
    private final CoachSessions sessions;
    private final JsonMapper mapper;

    public NotificationListener(NotificationService service, CoachSessions sessions, JsonMapper mapper) {
        this.service = service;
        this.sessions = sessions;
        this.mapper = mapper;
    }

    @KafkaListener(topics = "${gymflow.kafka.topic}")
    public void onMessage(String payload) {
        EvenementPlanning evenement;
        try {
            evenement = mapper.readValue(payload, EvenementPlanning.class);
        } catch (JacksonException e) {
            // Message illisible : on l'ignore (le relire ne changerait rien)
            log.warn("Message Kafka ignore (JSON invalide) : {}", payload);
            return;
        }
        // Une erreur de base de donnees remonte : Kafka reessaiera le message
        Optional<Notification> notification = service.enregistrer(evenement);
        if (notification.isEmpty()) {
            log.debug("Evenement {} ignore (doublon ou type inconnu)", evenement.eventId());
            return;
        }
        Notification n = notification.get();
        int envois = sessions.envoyer(n.getCoachId(), mapper.writeValueAsString(NotificationDto.de(n)));
        log.info("Notification {} ({}) pour le coach {} : poussee a {} connexion(s)", n.getId(), n.getType(), n.getCoachId(), envois);
    }
}
