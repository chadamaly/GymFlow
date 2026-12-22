package fr.upec.episen.qrcode.orchestration;

import java.time.Instant;

/**
 * Question asked to the reservation service (planning, use case 2).
 * Implementation chosen by gymflow.reservation.mode: "http" (default, calls the service)
 * or "stub" (fake answers, no call).
 */
public interface ReservationClient {

    /**
     * @return true if the member has a booked one-hour slot in progress at {@code instant}
     *         in gym {@code salleId} (free access, class, rehabilitation or physiotherapy)
     * @throws RuntimeException if the service cannot answer (the caller then refuses access)
     */
    boolean aUneReservationEnCours(String usagerId, String salleId, Instant instant);
}
