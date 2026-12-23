package fr.upec.episen.reservation.repository;

import fr.upec.episen.reservation.domain.Cours;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CoursRepository extends JpaRepository<Cours, Long> {

    List<Cours> findByCoachIdOrderByDebut(String coachId);

    /** Cours a venir, qui commencent avant {@code limite}, sans aucun inscrit et pas encore signales. */
    @Query("""
            select c from Cours c
            where c.alerteVideEnvoyee = false
              and c.debut > :maintenant
              and c.debut <= :limite
              and not exists (select 1 from Inscription i where i.coursId = c.id)
            """)
    List<Cours> findCoursVidesAAlerter(@Param("maintenant") Instant maintenant, @Param("limite") Instant limite);

    /** Marque l'alerte comme envoyee. Renvoie 1 si on est le premier a le faire, 0 sinon (evite les doublons entre replicas). */
    @Modifying
    @Query("update Cours c set c.alerteVideEnvoyee = true where c.id = :id and c.alerteVideEnvoyee = false")
    int marquerAlerteEnvoyee(@Param("id") Long id);
}
