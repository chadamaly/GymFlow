package fr.upec.episen.qrcode.orchestration;

import java.time.Instant;

/**
 * Question asked to the reservation service (planning, developer B).
 * Implementation chosen by gymflow.reservation.mode: "stub" (default, until the service is
 * delivered) or "http".
 */
public interface ReservationClient {

    /**
     * @return true if the member has a booked one-hour slot in progress at {@code instant}
     *         in gym {@code salleId} (free access, class, rehabilitation or physiotherapy)
     * @throws RuntimeException if the service cannot answer (the caller then refuses access)
     */
    boolean aUneReservationEnCours(String usagerId, String salleId, Instant instant);
}
