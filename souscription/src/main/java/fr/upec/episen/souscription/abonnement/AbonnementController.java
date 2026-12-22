package fr.upec.episen.souscription.abonnement;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Subscriptions. Public URL: /api/souscription/... (Kong strips the prefix).
 * The member is identified by the "sub" claim of their Keycloak token.
 */
@RestController
public class AbonnementController {

    private final AbonnementRepository repository;
    private final Clock clock;

    public AbonnementController(AbonnementRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /**
     * Internal call (no token, see SecurityConfig): is this member's subscription active?
     * Used by the access control of use case 1. {@code instant} defaults to now.
     */
    @GetMapping("/interne/abonnements/actif")
    public AbonnementActifReponse estActif(@RequestParam @NotBlank String usagerId,
                                           @RequestParam(required = false) Instant instant) {
        Instant quand = instant != null ? instant : clock.instant();
        return new AbonnementActifReponse(repository.existeActif(usagerId, quand));
    }

    /** Creates an ACTIVE subscription for the logged-in member, starting now (tests and demo). */
    @PostMapping("/abonnements")
    @ResponseStatus(HttpStatus.CREATED)
    public AbonnementDto creer(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody NouvelAbonnement demande) {
        Instant debut = clock.instant();
        Instant fin = debut.plus(Duration.ofDays(demande.dureeJours() != null ? demande.dureeJours() : 30));
        Abonnement abonnement = repository.save(new Abonnement(jwt.getSubject(), demande.formule(), debut, fin));
        return AbonnementDto.de(abonnement);
    }

    /** Subscriptions of the logged-in member, most recent end date first. */
    @GetMapping("/abonnements/moi")
    public List<AbonnementDto> mesAbonnements(@AuthenticationPrincipal Jwt jwt) {
        return repository.findByUsagerIdOrderByDateFinDesc(jwt.getSubject()).stream()
                .map(AbonnementDto::de)
                .toList();
    }

    public record AbonnementActifReponse(boolean actif) {
    }

    public record NouvelAbonnement(@NotBlank @Size(max = 50) String formule,
                                   @Min(1) @Max(366) Integer dureeJours) {
    }

    public record AbonnementDto(UUID id, String usagerId, String formule,
                                Instant dateDebut, Instant dateFin, StatutAbonnement statut) {
        static AbonnementDto de(Abonnement a) {
            return new AbonnementDto(a.getId(), a.getUsagerId(), a.getFormule(),
                    a.getDateDebut(), a.getDateFin(), a.getStatut());
        }
    }
}
