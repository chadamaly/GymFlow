package fr.upec.episen.reservation.web;

import fr.upec.episen.reservation.domain.Cours;
import fr.upec.episen.reservation.domain.Inscription;
import fr.upec.episen.reservation.service.PlanningService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** API du planning. Exposee sur /api/reservation/cours (Kong retire le prefixe /api/reservation). */
@RestController
@RequestMapping("/cours")
public class CoursController {

    public record NouveauCours(@NotBlank String coachId, @NotBlank String titre, String salleId,
                               @NotNull Instant debut, @Min(1) int capacite) {
    }

    public record NouvelleInscription(@NotBlank String usagerId) {
    }

    public record CoursDto(Long id, String coachId, String titre, String salleId, String debut, int capacite, long nbInscrits) {
    }

    public record InscriptionDto(Long id, Long coursId, String usagerId, String creeLe) {
    }

    private final PlanningService planning;

    public CoursController(PlanningService planning) {
        this.planning = planning;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CoursDto planifier(@Valid @RequestBody NouveauCours requete) {
        Cours c = planning.planifier(requete.coachId(), requete.titre(), requete.salleId(), requete.debut(), requete.capacite());
        return dto(c);
    }

    @GetMapping
    public List<CoursDto> agenda(@RequestParam String coachId) {
        return planning.agenda(coachId).stream().map(this::dto).toList();
    }

    @GetMapping("/{id}")
    public CoursDto detail(@PathVariable Long id) {
        return dto(planning.trouver(id));
    }

    @PostMapping("/{id}/inscriptions")
    @ResponseStatus(HttpStatus.CREATED)
    public InscriptionDto inscrire(@PathVariable Long id, @Valid @RequestBody NouvelleInscription requete) {
        return dto(planning.inscrire(id, requete.usagerId()));
    }

    @GetMapping("/{id}/inscriptions")
    public List<InscriptionDto> inscriptions(@PathVariable Long id) {
        return planning.inscriptionsDuCours(id).stream().map(this::dto).toList();
    }

    private CoursDto dto(Cours c) {
        return new CoursDto(c.getId(), c.getCoachId(), c.getTitre(), c.getSalleId(), c.getDebut().toString(),
                c.getCapacite(), planning.nbInscrits(c.getId()));
    }

    private InscriptionDto dto(Inscription i) {
        return new InscriptionDto(i.getId(), i.getCoursId(), i.getUsagerId(), i.getCreeLe().toString());
    }
}
