package fr.upec.episen.notification.ws;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

/** Registre des WebSockets ouvertes, par coach (un coach peut avoir plusieurs onglets / appareils). */
@Component
public class CoachSessions {

    private static final Logger log = LoggerFactory.getLogger(CoachSessions.class);

    private final Map<String, Map<String, WebSocketSession>> sessions = new ConcurrentHashMap<>();

    public void ajouter(String coachId, WebSocketSession session) {
        sessions.computeIfAbsent(coachId, k -> new ConcurrentHashMap<>()).put(session.getId(), session);
    }

    public void retirer(String coachId, WebSocketSession session) {
        Map<String, WebSocketSession> duCoach = sessions.get(coachId);
        if (duCoach != null) {
            duCoach.remove(session.getId());
            if (duCoach.isEmpty()) {
                sessions.remove(coachId, duCoach);
            }
        }
    }

    public int nbConnexions(String coachId) {
        Map<String, WebSocketSession> duCoach = sessions.get(coachId);
        return duCoach == null ? 0 : duCoach.size();
    }

    /** Envoie un texte a toutes les connexions du coach. Renvoie le nombre d'envois reussis. */
    public int envoyer(String coachId, String json) {
        Map<String, WebSocketSession> duCoach = sessions.get(coachId);
        if (duCoach == null) {
            return 0;
        }
        int ok = 0;
        for (WebSocketSession s : duCoach.values()) {
            try {
                if (s.isOpen()) {
                    synchronized (s) { // WebSocketSession n'accepte pas deux envois simultanes
                        s.sendMessage(new TextMessage(json));
                    }
                    ok++;
                }
            } catch (IOException | RuntimeException ex) {
                log.warn("Envoi impossible vers la session {} du coach {} : {}", s.getId(), coachId, ex.getMessage());
            }
        }
        return ok;
    }
}
