package fr.upec.episen.qrcode.orchestration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/** gymflow.reservation.mode selects the ReservationClient implementation; stub by default. */
class ModeReservationTest {

    @Configuration
    @EnableConfigurationProperties(OrchestrationProperties.class)
    static class Proprietes {
    }

    private final ApplicationContextRunner contexte = new ApplicationContextRunner()
            .withUserConfiguration(Proprietes.class, OrchestrationConfig.class);

    @Test
    void stubParDefaut() {
        contexte.run(ctx -> assertThat(ctx.getBean(ReservationClient.class)).isInstanceOf(StubReservationClient.class));
    }

    @Test
    void modeHttp() {
        contexte.withPropertyValues("gymflow.reservation.mode=http")
                .run(ctx -> assertThat(ctx.getBean(ReservationClient.class)).isInstanceOf(HttpReservationClient.class));
    }

    @Test
    void stubConfigurable() {
        contexte.withPropertyValues("gymflow.reservation.stub.usagers-avec-reservation=u-1, u-2")
                .run(ctx -> {
                    ReservationClient client = ctx.getBean(ReservationClient.class);
                    assertThat(client.aUneReservationEnCours("u-1", "salle-1", Instant.now())).isTrue();
                    assertThat(client.aUneReservationEnCours("u-2", "salle-9", Instant.now())).isTrue();
                    assertThat(client.aUneReservationEnCours("u-3", "salle-1", Instant.now())).isFalse();
                });
    }

    @Test
    void stubVideNePermetPersonne() {
        contexte.run(ctx -> assertThat(ctx.getBean(ReservationClient.class)
                .aUneReservationEnCours("u-1", "salle-1", Instant.now())).isFalse());
    }
}
