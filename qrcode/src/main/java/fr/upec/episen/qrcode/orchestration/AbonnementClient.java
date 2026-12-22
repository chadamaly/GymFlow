package fr.upec.episen.qrcode.orchestration;

import java.time.Instant;

/** Question asked to the souscription service. */
public interface AbonnementClient {

    /**
     * @return true if the member has an active subscription at {@code instant}
     * @throws RuntimeException if the service cannot answer (the caller then refuses access)
     */
    boolean estActif(String usagerId, Instant instant);
}
