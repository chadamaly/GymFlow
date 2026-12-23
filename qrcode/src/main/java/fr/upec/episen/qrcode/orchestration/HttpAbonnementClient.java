package fr.upec.episen.qrcode.orchestration;

import org.springframework.web.client.RestClient;

import java.time.Instant;

/**
 * Calls souscription: GET {url}/interne/abonnements/actif?usagerId=&instant= -> {"actif": true|false}.
 * The RestClient is built with timeouts (see OrchestrationConfig).
 */
public class HttpAbonnementClient implements AbonnementClient {

    private final RestClient restClient;

    public HttpAbonnementClient(RestClient restClient) {
        this.restClient = restClient;
    }

    @Override
    public boolean estActif(String usagerId, Instant instant) {
        Reponse reponse = restClient.get()
                .uri(b -> b.path("/interne/abonnements/actif")
                        .queryParam("usagerId", usagerId)
                        .queryParam("instant", instant.toString())
                        .build())
                .retrieve()          // 4xx / 5xx -> exception -> access refused (fail-closed)
                .body(Reponse.class);
        if (reponse == null || reponse.actif() == null) {
            throw new IllegalStateException("Unexpected answer from souscription: " + reponse);
        }
        return reponse.actif();
    }

    record Reponse(Boolean actif) {
    }
}
