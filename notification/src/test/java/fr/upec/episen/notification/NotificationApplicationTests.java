package fr.upec.episen.notification;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// Pas de broker Kafka dans la CI : on n'y demarre pas le consommateur
@SpringBootTest(properties = "spring.kafka.listener.auto-startup=false")
class NotificationApplicationTests {

    @Test
    void contextLoads() {
    }

}
