package fr.upec.episen.reservation.repository;

import fr.upec.episen.reservation.domain.Inscription;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InscriptionRepository extends JpaRepository<Inscription, Long> {

    long countByCoursId(Long coursId);

    boolean existsByCoursIdAndUsagerId(Long coursId, String usagerId);

    List<Inscription> findByCoursIdOrderByCreeLe(Long coursId);
}
