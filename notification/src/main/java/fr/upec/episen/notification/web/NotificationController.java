package fr.upec.episen.notification.web;

import fr.upec.episen.notification.domain.Notification;
import fr.upec.episen.notification.service.NotificationService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Historique des notifications d'un coach. Exposee sur /api/notification/notifications. */
@RestController
@RequestMapping("/notifications")
public class NotificationController {

    /** Meme forme JSON que ce qui est pousse par WebSocket. */
    public record NotificationDto(Long id, String type, Long coursId, String titre, String message, String creeLe, boolean lue) {
        public static NotificationDto de(Notification n) {
            return new NotificationDto(n.getId(), n.getType(), n.getCoursId(), n.getTitre(), n.getMessage(),
                    n.getCreeLe().toString(), n.isLue());
        }
    }

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public List<NotificationDto> dernieres(@RequestParam String coachId) {
        return service.dernieres(coachId).stream().map(NotificationDto::de).toList();
    }

    @PostMapping("/{id}/lue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marquerLue(@PathVariable Long id) {
        service.marquerLue(id);
    }
}
