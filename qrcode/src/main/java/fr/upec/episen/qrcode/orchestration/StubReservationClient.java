package fr.upec.episen.qrcode.orchestration;

import java.time.Instant;
import java.util.Set;

/**
 * Fake reservation service (gymflow.reservation.mode=stub, the default until developer B
 * delivers the real one): the members listed in
 * gymflow.reservation.stub.usagers-avec-reservation have a booking in every gym, at any time.
 */
public class StubReservationClient implements ReservationClient {

    private final Set<String> usagersAvecReservation;

    public StubReservationClient(Iterable<String> usagersAvecReservation) {
        java.util.HashSet<String> ids = new java.util.HashSet<>();
        usagersAvecReservation.forEach(id -> {
            if (id != null && !id.isBlank()) {
                ids.add(id.trim());
            }
        });
        this.usagersAvecReservation = Set.copyOf(ids);
    }

    @Override
    public boolean aUneReservationEnCours(String usagerId, String salleId, Instant instant) {
        return usagersAvecReservation.contains(usagerId);
    }
}
