package fr.upec.episen.notification.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import fr.upec.episen.notification.domain.Notification;
import fr.upec.episen.notification.event.EvenementPlanning;
import fr.upec.episen.notification.repository.NotificationRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock NotificationRepository repository;

    private EvenementPlanning evenement(String type, String eventId) {
        return new EvenementPlanning(eventId, type, 5L, "coach-1", "Yoga", "2026-12-21T12:00:00Z", "u1", 3, 10, "2026-12-21T10:00:00Z");
    }

    @Test
    void uneInscriptionDevientUneNotificationPourLeCoach() {
        NotificationService service = new NotificationService(repository);
        when(repository.existsByEventId("e1")).thenReturn(false);
        when(repository.save(any(Notification.class))).thenAnswer(a -> a.getArgument(0));

        Optional<Notification> n = service.enregistrer(evenement(EvenementPlanning.INSCRIPTION_CREEE, "e1"));

        assertThat(n).isPresent();
        assertThat(n.get().getCoachId()).isEqualTo("coach-1");
        assertThat(n.get().getType()).isEqualTo("INSCRIPTION_CREEE");
        assertThat(n.get().getMessage()).contains("Nouvel inscrit").contains("Yoga").contains("3/10");
    }

    @Test
    void unCoursVideDevientUneAlerte() {
        NotificationService service = new NotificationService(repository);
        when(repository.existsByEventId("e2")).thenReturn(false);
        when(repository.save(any(Notification.class))).thenAnswer(a -> a.getArgument(0));

        Optional<Notification> n = service.enregistrer(evenement(EvenementPlanning.COURS_VIDE, "e2"));

        assertThat(n).isPresent();
        assertThat(n.get().getMessage()).contains("personne n'est inscrit").contains("Yoga");
    }

    @Test
    void unEvenementDejaTraiteEstIgnore() {
        NotificationService service = new NotificationService(repository);
        when(repository.existsByEventId("e1")).thenReturn(true);

        assertThat(service.enregistrer(evenement(EvenementPlanning.INSCRIPTION_CREEE, "e1"))).isEmpty();
        verify(repository, never()).save(any());
    }

    @Test
    void unTypeInconnuEstIgnore() {
        NotificationService service = new NotificationService(repository);
        when(repository.existsByEventId("e3")).thenReturn(false);

        assertThat(service.enregistrer(evenement("AUTRE", "e3"))).isEmpty();
        verify(repository, never()).save(any());
    }
}
