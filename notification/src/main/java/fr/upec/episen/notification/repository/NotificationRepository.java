package fr.upec.episen.notification.repository;

import fr.upec.episen.notification.domain.Notification;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    boolean existsByEventId(String eventId);

    List<Notification> findTop100ByCoachIdOrderByCreeLeDesc(String coachId);
}
