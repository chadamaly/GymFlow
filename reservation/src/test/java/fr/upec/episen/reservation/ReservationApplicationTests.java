package fr.upec.episen.reservation;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "planning.alerte.enabled=false")
class ReservationApplicationTests {

    @Test
    void contextLoads() {
    }

}
