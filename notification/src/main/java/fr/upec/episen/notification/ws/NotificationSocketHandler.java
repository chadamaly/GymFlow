package fr.upec.episen.notification.ws;

import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * WebSocket du portail pro : {@code /ws/notifications?coachId=...}
 * (via Kong : {@code wss://<hote>/api/notification/ws/notifications?coachId=...}).
 * Le serveur ne fait que pousser les notifications ; le client envoie "ping" de temps en temps pour garder
 * la connexion ouverte a travers Kong / HAProxy, le serveur repond "pong".
 */
@Component
public class NotificationSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(NotificationSocketHandler.class);
    static final String COACH_ID = "coachId";

    private final CoachSessions sessions;

    public NotificationSocketHandler(CoachSessions sessions) {
        this.sessions = sessions;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String coachId = coachId(session);
        if (coachId == null || coachId.isBlank()) {
            session.close(CloseStatus.POLICY_VIOLATION.withReason("coachId manquant"));
            return;
        }
        session.getAttributes().put(COACH_ID, coachId);
        sessions.ajouter(coachId, session);
        log.info("Coach {} connecte (session {}, {} connexion(s))", coachId, session.getId(), sessions.nbConnexions(coachId));
        session.sendMessage(new TextMessage("{\"type\":\"CONNECTE\",\"coachId\":\"" + coachId.replace("\"", "") + "\"}"));
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws IOException {
        if ("ping".equals(message.getPayload())) {
            session.sendMessage(new TextMessage("pong"));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        Object coachId = session.getAttributes().get(COACH_ID);
        if (coachId != null) {
            sessions.retirer(coachId.toString(), session);
            log.info("Coach {} deconnecte (session {})", coachId, session.getId());
        }
    }

    private static String coachId(WebSocketSession session) {
        if (session.getUri() == null) {
            return null;
        }
        return UriComponentsBuilder.fromUri(session.getUri()).build().getQueryParams().getFirst(COACH_ID);
    }
}
