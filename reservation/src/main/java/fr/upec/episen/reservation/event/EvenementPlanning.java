package fr.upec.episen.reservation.event;

/**
 * Message publie sur le topic Kafka {@code gymflow.inscriptions} (JSON). Cle Kafka = coachId.
 * Contrat partage avec le service notification (meme record cote consommateur).
 *
 * @param eventId    identifiant unique (permet au consommateur d'ignorer un doublon)
 * @param type       INSCRIPTION_CREEE ou COURS_VIDE
 * @param usagerId   renseigne uniquement pour INSCRIPTION_CREEE
 * @param debut      debut du cours, ISO-8601 UTC
 * @param survenuLe  horodatage de l'evenement, ISO-8601 UTC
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
