package fr.upec.episen.reservation;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class ReservationConfig {

    /** Horloge injectable (remplacee par une horloge fixe dans les tests). */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}
