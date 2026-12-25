package fr.upec.episen.notification.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import fr.upec.episen.notification.domain.Notification;
import fr.upec.episen.notification.service.NotificationService;
import fr.upec.episen.notification.ws.CoachSessions;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class NotificationListenerTest {

    private static final String PAYLOAD = """
            {"eventId":"e1","type":"INSCRIPTION_CREEE","coursId":5,"coachId":"coach-1","titre":"Yoga",
             "debut":"2026-12-21T12:00:00Z","usagerId":"u1","nbInscrits":3,"capacite":10,"survenuLe":"2026-12-21T10:00:00Z"}
            """;

    NotificationService service = mock(NotificationService.class);
    CoachSessions sessions = mock(CoachSessions.class);
    NotificationListener listener = new NotificationListener(service, sessions, JsonMapper.builder().build());

    private Notification notification() {
        Notification n = new Notification();
        n.setId(42L);
        n.setEventId("e1");
        n.setCoachId("coach-1");
        n.setType("INSCRIPTION_CREEE");
        n.setCoursId(5L);
        n.setTitre("Yoga");
        n.setMessage("Nouvel inscrit au cours \"Yoga\"");
        n.setCreeLe(Instant.parse("2026-12-21T10:00:01Z"));
        return n;
    }

    @Test
    void unEvenementKafkaEstPousseAuCoachParWebSocket() {
        when(service.enregistrer(any(EvenementPlanning.class))).thenReturn(Optional.of(notification()));

        listener.onMessage(PAYLOAD);

        ArgumentCaptor<EvenementPlanning> evenement = ArgumentCaptor.forClass(EvenementPlanning.class);
        verify(service).enregistrer(evenement.capture());
        assertThat(evenement.getValue().coachId()).isEqualTo("coach-1");
        assertThat(evenement.getValue().nbInscrits()).isEqualTo(3);

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(sessions).envoyer(eq("coach-1"), json.capture());
        assertThat(json.getValue()).contains("\"id\":42").contains("\"type\":\"INSCRIPTION_CREEE\"").contains("Nouvel inscrit");
    }

    @Test
    void unDoublonNEstPasRepousse() {
        when(service.enregistrer(any(EvenementPlanning.class))).thenReturn(Optional.empty());

        listener.onMessage(PAYLOAD);

        verify(sessions, never()).envoyer(anyString(), anyString());
    }

    @Test
    void unMessageIllisibleEstIgnoreSansException() {
        listener.onMessage("pas du json");

        verify(service, never()).enregistrer(any());
        verify(sessions, never()).envoyer(anyString(), anyString());
    }
}
