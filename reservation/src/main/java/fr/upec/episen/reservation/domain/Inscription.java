package fr.upec.episen.reservation.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Inscription d'un usager a un cours (un usager ne peut s'inscrire qu'une fois par cours). */
@Entity
@Table(name = "inscription", uniqueConstraints = @UniqueConstraint(columnNames = {"cours_id", "usager_id"}))
@Getter
@Setter
@NoArgsConstructor
public class Inscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "cours_id", nullable = false)
    private Long coursId;

    @Column(name = "usager_id", nullable = false)
    private String usagerId;

    @Column(nullable = false)
    private Instant creeLe;
}
