package fr.upec.episen.qrcode.jeton;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface QrJetonRepository extends JpaRepository<QrJeton, UUID> {

    Optional<QrJeton> findByEmpreinte(String empreinte);
}
