package fr.upec.episen.qrcode.orchestration;

import org.springframework.web.client.RestClient;

import java.time.Instant;

/**
 * Calls reservation (gymflow.reservation.mode=http):
 * GET {url}/reservations/en-cours?usagerId=&salleId=&instant= -> {"reservee": true|false}.
 * CONTRACT TO BE CONFIRMED with developer B (owner of the reservation service).
 */
public class HttpReservationClient implements ReservationClient {

    private final RestClient restClient;

    public HttpReservationClient(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public boolean aUneReservationEnCours(String usagerId, String salleId, Instant instant) {
        Reponse reponse = restClient.get()
                .uri(b -> b.path("/reservations/en-cours")
                        .queryParam("usagerId", usagerId)
                        .queryParam("salleId", salleId)
                        .queryParam("instant", instant.toString())
                        .build())
                .retrieve()          // 4xx / 5xx -> exception -> access refused (fail-closed)
                .body(Reponse.class);
        if (reponse == null || reponse.reservee() == null) {
            throw new IllegalStateException("Unexpected answer from reservation: " + reponse);
        }
        return reponse.reservee();
    }

    record Reponse(Boolean reservee) {
    }
}
