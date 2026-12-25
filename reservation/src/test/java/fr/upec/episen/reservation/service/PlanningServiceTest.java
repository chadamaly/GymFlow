package fr.upec.episen.reservation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import fr.upec.episen.reservation.domain.Cours;
import fr.upec.episen.reservation.domain.Inscription;
import fr.upec.episen.reservation.event.EvenementPlanning;
import fr.upec.episen.reservation.repository.CoursRepository;
import fr.upec.episen.reservation.repository.InscriptionRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(MockitoExtension.class)
class PlanningServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-21T10:00:00Z");

    @Mock CoursRepository cours;
    @Mock InscriptionRepository inscriptions;
    @Mock ApplicationEventPublisher evenements;

    PlanningService service;

    @BeforeEach
    void init() {
        service = new PlanningService(cours, inscriptions, evenements, Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofHours(2));
    }

    private Cours unCours(long id, Instant debut, int capacite) {
        Cours c = new Cours();
        c.setId(id);
        c.setCoachId("coach-1");
        c.setTitre("Yoga");
        c.setDebut(debut);
        c.setCapacite(capacite);
        return c;
    }

    private EvenementPlanning evenementPublie() {
        ArgumentCaptor<Object> capteur = ArgumentCaptor.forClass(Object.class);
        verify(evenements).publishEvent(capteur.capture());
        return (EvenementPlanning) capteur.getValue();
    }

    @Test
    void inscrirePublieUnEvenementPourLeCoach() {
        when(cours.findById(7L)).thenReturn(Optional.of(unCours(7, NOW.plusSeconds(3 * 3600), 10)));
        when(inscriptions.existsByCoursIdAndUsagerId(7L, "u1")).thenReturn(false);
        when(inscriptions.countByCoursId(7L)).thenReturn(2L);
        when(inscriptions.save(any(Inscription.class))).thenAnswer(a -> a.getArgument(0));

        service.inscrire(7L, "u1");

        EvenementPlanning e = evenementPublie();
        assertThat(e.type()).isEqualTo(EvenementPlanning.INSCRIPTION_CREEE);
        assertThat(e.coachId()).isEqualTo("coach-1");
        assertThat(e.coursId()).isEqualTo(7L);
        assertThat(e.usagerId()).isEqualTo("u1");
        assertThat(e.nbInscrits()).isEqualTo(3);
        assertThat(e.capacite()).isEqualTo(10);
    }

    @Test
    void inscrireRefuseUnCoursComplet() {
        when(cours.findById(7L)).thenReturn(Optional.of(unCours(7, NOW.plusSeconds(3600), 2)));
        when(inscriptions.existsByCoursIdAndUsagerId(7L, "u1")).thenReturn(false);
        when(inscriptions.countByCoursId(7L)).thenReturn(2L);

        assertThatThrownBy(() -> service.inscrire(7L, "u1"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));
        verify(evenements, never()).publishEvent(any(Object.class));
    }

    @Test
    void inscrireRefuseUnDoublon() {
        when(cours.findById(7L)).thenReturn(Optional.of(unCours(7, NOW.plusSeconds(3600), 10)));
        when(inscriptions.existsByCoursIdAndUsagerId(7L, "u1")).thenReturn(true);

        assertThatThrownBy(() -> service.inscrire(7L, "u1")).isInstanceOf(ResponseStatusException.class);
        verify(inscriptions, never()).save(any());
        verify(evenements, never()).publishEvent(any(Object.class));
    }

    @Test
    void inscrireRefuseUnCoursDejaCommence() {
        when(cours.findById(7L)).thenReturn(Optional.of(unCours(7, NOW.minusSeconds(60), 10)));

        assertThatThrownBy(() -> service.inscrire(7L, "u1")).isInstanceOf(ResponseStatusException.class);
        verify(evenements, never()).publishEvent(any(Object.class));
    }

    @Test
    void inscrireSurCoursInconnuRenvoie404() {
        when(cours.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.inscrire(99L, "u1"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void planifierRefuseUnDebutDansLePasse() {
        assertThatThrownBy(() -> service.planifier("coach-1", "Yoga", "salle-1", NOW.minusSeconds(1), 10))
                .isInstanceOf(ResponseStatusException.class);
        verify(cours, never()).save(any());
    }

    @Test
    void alerterPublieUneAlertePourChaqueCoursVide() {
        Cours c = unCours(5, NOW.plusSeconds(3600), 10);
        when(cours.findCoursVidesAAlerter(NOW, NOW.plus(Duration.ofHours(2)))).thenReturn(List.of(c));
        when(cours.marquerAlerteEnvoyee(5L)).thenReturn(1);

        int n = service.alerterCoursVides();

        assertThat(n).isEqualTo(1);
        EvenementPlanning e = evenementPublie();
        assertThat(e.type()).isEqualTo(EvenementPlanning.COURS_VIDE);
        assertThat(e.coachId()).isEqualTo("coach-1");
        assertThat(e.nbInscrits()).isZero();
    }

    @Test
    void alerterNePublieRienSiUnAutreReplicaAdejaMarqueLeCours() {
        Cours c = unCours(5, NOW.plusSeconds(3600), 10);
        when(cours.findCoursVidesAAlerter(any(), any())).thenReturn(List.of(c));
        when(cours.marquerAlerteEnvoyee(anyLong())).thenReturn(0);

        assertThat(service.alerterCoursVides()).isZero();
        verify(evenements, never()).publishEvent(any(Object.class));
    }
}
