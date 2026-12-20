package fr.upec.episen.notification.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Notification destinee a un coach. Conservee pour que le coach retrouve ce qu'il a manque hors ligne. */
@Entity
@Table(name = "notification")
@Getter
@Setter
@NoArgsConstructor
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Identifiant de l'evenement Kafka d'origine : unique, pour ignorer une livraison en double. */
    @Column(nullable = false, unique = true)
    private String eventId;

    @Column(nullable = false)
    private String coachId;

    @Column(nullable = false)
    private String type;

    private Long coursId;

    private String titre;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(nullable = false)
    private Instant creeLe;

    @Column(nullable = false)
    private boolean lue;
}
