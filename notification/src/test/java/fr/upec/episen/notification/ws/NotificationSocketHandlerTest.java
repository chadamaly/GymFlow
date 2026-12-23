package fr.upec.episen.notification.ws;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.HashMap;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

class NotificationSocketHandlerTest {

    private WebSocketSession session(String uri) {
        WebSocketSession s = mock(WebSocketSession.class);
        when(s.getId()).thenReturn("s1");
        when(s.getUri()).thenReturn(URI.create(uri));
        when(s.getAttributes()).thenReturn(new HashMap<>());
        return s;
    }

    @Test
    void laConnexionEstEnregistreeSousLeCoachDeLUrl() throws Exception {
        CoachSessions registre = new CoachSessions();
        NotificationSocketHandler handler = new NotificationSocketHandler(registre);
        WebSocketSession s = session("ws://h/ws/notifications?coachId=coach-1");

        handler.afterConnectionEstablished(s);

        assertThat(registre.nbConnexions("coach-1")).isEqualTo(1);
        verify(s).sendMessage(any(TextMessage.class));

        handler.afterConnectionClosed(s, CloseStatus.NORMAL);
        assertThat(registre.nbConnexions("coach-1")).isZero();
    }

    @Test
    void sansCoachIdLaConnexionEstRefusee() throws Exception {
        CoachSessions registre = new CoachSessions();
        NotificationSocketHandler handler = new NotificationSocketHandler(registre);
        WebSocketSession s = session("ws://h/ws/notifications");

        handler.afterConnectionEstablished(s);

        verify(s).close(any(CloseStatus.class));
        verify(s, never()).sendMessage(any());
    }

    @Test
    void pingRecoitPong() throws Exception {
        NotificationSocketHandler handler = new NotificationSocketHandler(new CoachSessions());
        WebSocketSession s = session("ws://h/ws/notifications?coachId=coach-1");

        handler.handleMessage(s, new TextMessage("ping"));

        verify(s).sendMessage(new TextMessage("pong"));
    }
}
