package fr.upec.episen.notification.event;

/**
 * Message lu sur le topic Kafka {@code gymflow.inscriptions} (JSON), publie par le service reservation.
 * Meme contrat que {@code fr.upec.episen.reservation.event.EvenementPlanning}.
 */
public record EvenementPlanning(
        String eventId,
        String type,
        Long coursId,
        String coachId,
        String titre,
        String debut,
        String usagerId,
        int nbInscrits,
        int capacite,
        String survenuLe) {

    public static final String INSCRIPTION_CREEE = "INSCRIPTION_CREEE";
    public static final String COURS_VIDE = "COURS_VIDE";
}
