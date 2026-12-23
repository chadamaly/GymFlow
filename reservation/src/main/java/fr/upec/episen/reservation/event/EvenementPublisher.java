package fr.upec.episen.reservation.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * Publie les evenements du planning sur Kafka. L'envoi n'a lieu qu'APRES le commit de la transaction
 * (sinon un coach pourrait etre prevenu d'une inscription finalement annulee).
 */
@Component
public class EvenementPublisher {

    private static final Logger log = LoggerFactory.getLogger(EvenementPublisher.class);

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper mapper;
    private final String topic;

    public EvenementPublisher(KafkaTemplate<String, String> kafka, JsonMapper mapper,
                              @Value("${gymflow.kafka.topic}") String topic) {
        this.kafka = kafka;
        this.mapper = mapper;
        this.topic = topic;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void publier(EvenementPlanning evenement) {
        String json = mapper.writeValueAsString(evenement);
        kafka.send(topic, evenement.coachId(), json).whenComplete((resultat, erreur) -> {
            if (erreur != null) {
                log.error("Echec d'envoi de l'evenement {} sur {}", evenement.eventId(), topic, erreur);
            } else {
                log.info("Evenement {} ({}) publie sur {} pour le coach {}",
                        evenement.eventId(), evenement.type(), topic, evenement.coachId());
            }
        });
    }
}
