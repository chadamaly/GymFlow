package fr.upec.episen.notification.ws;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

class CoachSessionsTest {

    private WebSocketSession session(String id, boolean ouverte) {
        WebSocketSession s = mock(WebSocketSession.class);
        when(s.getId()).thenReturn(id);
        when(s.isOpen()).thenReturn(ouverte);
        return s;
    }

    @Test
    void envoieAToutesLesConnexionsDuCoachSeulement() throws IOException {
        CoachSessions registre = new CoachSessions();
        WebSocketSession onglet1 = session("a", true);
        WebSocketSession onglet2 = session("b", true);
        WebSocketSession autreCoach = session("c", true);
        registre.ajouter("coach-1", onglet1);
        registre.ajouter("coach-1", onglet2);
        registre.ajouter("coach-2", autreCoach);

        int envois = registre.envoyer("coach-1", "{\"x\":1}");

        assertThat(envois).isEqualTo(2);
        verify(onglet1).sendMessage(any(TextMessage.class));
        verify(onglet2).sendMessage(any(TextMessage.class));
        verify(autreCoach, never()).sendMessage(any());
    }

    @Test
    void personneDeConnecteNeProvoquePasdErreur() {
        assertThat(new CoachSessions().envoyer("coach-9", "{}")).isZero();
    }

    @Test
    void uneSessionRetireeNeRecoitPlusRien() throws IOException {
        CoachSessions registre = new CoachSessions();
        WebSocketSession s = session("a", true);
        registre.ajouter("coach-1", s);
        registre.retirer("coach-1", s);

        assertThat(registre.nbConnexions("coach-1")).isZero();
        assertThat(registre.envoyer("coach-1", "{}")).isZero();
        verify(s, never()).sendMessage(any());
    }

    @Test
    void uneSessionFermeeEstIgnoree() throws IOException {
        CoachSessions registre = new CoachSessions();
        WebSocketSession s = session("a", false);
        registre.ajouter("coach-1", s);

        assertThat(registre.envoyer("coach-1", "{}")).isZero();
        verify(s, never()).sendMessage(any());
    }
}
