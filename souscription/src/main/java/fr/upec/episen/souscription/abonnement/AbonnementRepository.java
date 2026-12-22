package fr.upec.episen.souscription.abonnement;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AbonnementRepository extends JpaRepository<Abonnement, UUID> {

    /** Same rule as {@link Abonnement#estActifA(Instant)}, evaluated by the database. */
    @Query("""
            select count(a) > 0 from Abonnement a
            where a.usagerId = :usagerId
              and a.statut = fr.upec.episen.souscription.abonnement.StatutAbonnement.ACTIF
              and a.dateDebut <= :instant
              and a.dateFin > :instant
            """)
    boolean existeActif(@Param("usagerId") String usagerId, @Param("instant") Instant instant);

    List<Abonnement> findByUsagerIdOrderByDateFinDesc(String usagerId);
}
