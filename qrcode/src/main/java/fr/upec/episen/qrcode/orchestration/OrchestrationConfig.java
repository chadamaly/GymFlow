package fr.upec.episen.qrcode.orchestration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Wiring of the access-control orchestration: HTTP clients with timeouts, threads. */
@Configuration
public class OrchestrationConfig {

    private static final Logger log = LoggerFactory.getLogger(OrchestrationConfig.class);

    /** Threads of the parallel calls: one cheap virtual thread per call (Java 21). */
    @Bean(destroyMethod = "close")
    public ExecutorService orchestrationExecutor() {
        return Executors.newVirtualThreadPerTaskExecutor();
    }

    @Bean
    public AbonnementClient abonnementClient(OrchestrationProperties proprietes) {
        return new HttpAbonnementClient(restClient(proprietes.souscription().url(), proprietes.http()));
    }

    @Bean
    @ConditionalOnProperty(name = "gymflow.reservation.mode", havingValue = "http")
    public ReservationClient httpReservationClient(OrchestrationProperties proprietes) {
        log.info("Reservation: real service at {}", proprietes.reservation().url());
        return new HttpReservationClient(restClient(proprietes.reservation().url(), proprietes.http()));
    }

    @Bean
    @ConditionalOnProperty(name = "gymflow.reservation.mode", havingValue = "stub", matchIfMissing = true)
    public ReservationClient stubReservationClient(OrchestrationProperties proprietes) {
        var usagers = proprietes.reservation().stub().usagersAvecReservation();
        log.warn("Reservation: STUB mode, members with a booking = {}", usagers);
        return new StubReservationClient(usagers);
    }

    private static RestClient restClient(URI baseUrl, OrchestrationProperties.Http http) {
        SimpleClientHttpRequestFactory fabrique = new SimpleClientHttpRequestFactory();
        fabrique.setConnectTimeout(http.connectTimeout());
        fabrique.setReadTimeout(http.readTimeout());
        return RestClient.builder()
                .baseUrl(baseUrl.toString())
                .requestFactory(fabrique)
                .build();
    }
}
