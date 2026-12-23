package fr.upec.episen.reservation.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;
import tools.jackson.databind.json.JsonMapper;

class EvenementPublisherTest {

    @SuppressWarnings("unchecked")
    @Test
    void publieLeJsonSurLeTopicAvecLeCoachCommeCle() {
        KafkaTemplate<String, String> kafka = mock(KafkaTemplate.class);
        when(kafka.send(eq("gymflow.inscriptions"), eq("coach-1"), org.mockito.ArgumentMatchers.anyString()))
                .thenReturn(new CompletableFuture<SendResult<String, String>>());
        EvenementPublisher publisher = new EvenementPublisher(kafka, JsonMapper.builder().build(), "gymflow.inscriptions");

        publisher.publier(new EvenementPlanning("id-1", EvenementPlanning.COURS_VIDE, 5L, "coach-1", "Yoga",
                "2026-12-21T12:00:00Z", null, 0, 10, "2026-12-21T10:00:00Z"));

        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(kafka).send(eq("gymflow.inscriptions"), eq("coach-1"), json.capture());
        assertThat(json.getValue())
                .contains("\"type\":\"COURS_VIDE\"")
                .contains("\"coachId\":\"coach-1\"")
                .contains("\"coursId\":5");
    }
}
