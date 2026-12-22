package fr.upec.episen.qrcode.acces;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface JournalAccesRepository extends JpaRepository<JournalAcces, UUID> {
}
