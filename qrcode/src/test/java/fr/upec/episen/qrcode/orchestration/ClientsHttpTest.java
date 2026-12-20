package fr.upec.episen.qrcode.orchestration;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.startsWith;

/** HTTP clients against a fake server (MockRestServiceServer): URL, parameters, answers, errors. */
class ClientsHttpTest {

    private static final Instant INSTANT = Instant.parse("2026-12-20T10:00:00Z");

    // ---------- reservation (contract to be confirmed with developer B) ----------

    @Test
    void reservationAppelleLeContratEtLitLaReponse() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://reservation:8080");
        MockRestServiceServer serveur = MockRestServiceServer.bindTo(builder).build();
        HttpReservationClient client = new HttpReservationClient(builder.build());

        serveur.expect(requestTo(startsWith("http://reservation:8080/reservations/en-cours")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("usagerId", "u-1"))
                .andExpect(queryParam("salleId", "salle-1"))
                .andExpect(queryParam("instant", "2026-12-20T10:00:00Z"))
                .andRespond(withSuccess("{\"reservee\":true}", MediaType.APPLICATION_JSON));
        serveur.expect(requestTo(startsWith("http://reservation:8080/reservations/en-cours")))
                .andRespond(withSuccess("{\"reservee\":false}", MediaType.APPLICATION_JSON));

        assertThat(client.aUneReservationEnCours("u-1", "salle-1", INSTANT)).isTrue();
        assertThat(client.aUneReservationEnCours("u-1", "salle-1", INSTANT)).isFalse();
        serveur.verify();
    }

    @Test
    void reservationEnErreurLeveUneException() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://reservation:8080");
        MockRestServiceServer serveur = MockRestServiceServer.bindTo(builder).build();
        HttpReservationClient client = new HttpReservationClient(builder.build());

        serveur.expect(requestTo(startsWith("http://reservation:8080/reservations/en-cours")))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.aUneReservationEnCours("u-1", "salle-1", INSTANT))
                .isInstanceOf(RestClientException.class);
    }

    @Test
    void reservationReponseIncompleteLeveUneException() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://reservation:8080");
        MockRestServiceServer serveur = MockRestServiceServer.bindTo(builder).build();
        HttpReservationClient client = new HttpReservationClient(builder.build());

        serveur.expect(requestTo(startsWith("http://reservation:8080/reservations/en-cours")))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.aUneReservationEnCours("u-1", "salle-1", INSTANT))
                .isInstanceOf(IllegalStateException.class);
    }

    // ---------- souscription ----------

    @Test
    void abonnementAppelleLEndpointInterne() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://souscription:8080");
        MockRestServiceServer serveur = MockRestServiceServer.bindTo(builder).build();
        HttpAbonnementClient client = new HttpAbonnementClient(builder.build());

        serveur.expect(requestTo(startsWith("http://souscription:8080/interne/abonnements/actif")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("usagerId", "u-1"))
                .andExpect(queryParam("instant", "2026-12-20T10:00:00Z"))
                .andRespond(withSuccess("{\"actif\":true}", MediaType.APPLICATION_JSON));

        assertThat(client.estActif("u-1", INSTANT)).isTrue();
        serveur.verify();
    }

    @Test
    void abonnementEnErreurLeveUneException() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://souscription:8080");
        MockRestServiceServer serveur = MockRestServiceServer.bindTo(builder).build();
        HttpAbonnementClient client = new HttpAbonnementClient(builder.build());

        serveur.expect(requestTo(startsWith("http://souscription:8080/interne/abonnements/actif")))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.estActif("u-1", INSTANT)).isInstanceOf(RestClientException.class);
    }
}
