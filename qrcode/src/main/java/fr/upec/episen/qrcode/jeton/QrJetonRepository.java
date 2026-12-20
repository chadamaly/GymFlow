package fr.upec.episen.qrcode.jeton;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface QrJetonRepository extends JpaRepository<QrJeton, UUID> {

    Optional<QrJeton> findByEmpreinte(String empreinte);

    /** Deletes one token; returns 0 if it was already deleted (e.g. used by a concurrent scan). */
    @Modifying
    @Transactional
    @Query("delete from QrJeton j where j.id = :id")
    int supprimerParId(@Param("id") UUID id);

    /** Deletes the tokens expired before {@code instant}; returns how many were deleted. */
    @Modifying
    @Transactional
    @Query("delete from QrJeton j where j.expireLe < :instant")
    int supprimerExpiresAvant(@Param("instant") Instant instant);
}
