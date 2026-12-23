package fr.upec.episen.reservation.domain;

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

/** Un cours collectif inscrit dans l'agenda d'un coach. */
@Entity
@Table(name = "cours")
@Getter
@Setter
@NoArgsConstructor
public class Cours {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String coachId;

    @Column(nullable = false)
    private String titre;

    private String salleId;

    @Column(nullable = false)
    private Instant debut;

    @Column(nullable = false)
    private int capacite;

    /** Vrai quand l'alerte "cours vide" a deja ete envoyee (une seule alerte par cours). */
    @Column(nullable = false)
    private boolean alerteVideEnvoyee;
}
