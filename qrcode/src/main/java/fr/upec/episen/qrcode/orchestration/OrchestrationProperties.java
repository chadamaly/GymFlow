package fr.upec.episen.qrcode.orchestration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.net.URI;
import java.time.Duration;
import java.util.List;

/**
 * Settings of the access-control orchestration (gymflow.*). Every value can be overridden
 * by an environment variable in K3s, e.g. GYMFLOW_RESERVATION_MODE=http.
 */
@ConfigurationProperties("gymflow")
public record OrchestrationProperties(@DefaultValue Acces acces,
                                      @DefaultValue Http http,
                                      @DefaultValue Souscription souscription,
                                      @DefaultValue Reservation reservation) {

    /** @param delaiMax overall time budget for the two parallel calls */
    public record Acces(@DefaultValue("2s") Duration delaiMax) {
    }

    /** Timeouts of every HTTP client (a hanging service must never block the door). */
    public record Http(@DefaultValue("500ms") Duration connectTimeout,
                       @DefaultValue("2s") Duration readTimeout) {
    }

    /** Internal address of the service inside the cluster. */
    public record Souscription(@DefaultValue("http://souscription:8080") URI url) {
    }

    /**
     * @param mode "stub" (default) or "http"
     * @param url  internal address of the reservation service
     * @param stub fake answers used while the real service is not delivered
     */
    public record Reservation(@DefaultValue("stub") String mode,
                              @DefaultValue("http://reservation:8080") URI url,
                              @DefaultValue Stub stub) {
    }

    /** @param usagersAvecReservation members who "have a booking" in every gym, at any time */
    public record Stub(@DefaultValue List<String> usagersAvecReservation) {
    }
}
