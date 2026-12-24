package fr.upec.episen.utilisateur.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.Instant;
import java.util.UUID;

@RestController
public class UtilisateurController {
    private final UtilisateurRepository repository;
    public UtilisateurController(UtilisateurRepository repository) { this.repository = repository; }

    @GetMapping("/utilisateurs/moi")
    public UtilisateurDto moi(@AuthenticationPrincipal Jwt jwt) {
        return dto(provisionner(jwt));
    }

    @PutMapping("/utilisateurs/moi")
    public UtilisateurDto modifier(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody MiseAJourProfil demande) {
        Utilisateur utilisateur = provisionner(jwt);
        utilisateur.mettreAJour(demande.prenom(), demande.nom(), demande.telephone(), demande.adresse(), demande.dateNaissance());
        return dto(repository.save(utilisateur));
    }

    @GetMapping("/interne/utilisateurs/{keycloakId}")
    public UtilisateurDto interne(@PathVariable String keycloakId) {
        return repository.findByKeycloakId(keycloakId).map(UtilisateurController::dto)
                .orElseThrow(() -> new UtilisateurAbsentException());
    }

    private Utilisateur provisionner(Jwt jwt) {
        return repository.findByKeycloakId(jwt.getSubject()).orElseGet(() -> {
            String email = jwt.getClaimAsString("email");
            if (email == null || email.isBlank()) throw new IllegalArgumentException("Le claim email est requis");
            return repository.save(new Utilisateur(jwt.getSubject(), email,
                    jwt.getClaimAsString("given_name"), jwt.getClaimAsString("family_name")));
        });
    }

    private static UtilisateurDto dto(Utilisateur u) {
        return new UtilisateurDto(u.getId(), u.getKeycloakId(), u.getEmail(), u.getPrenom(), u.getNom(),
                u.getTelephone(), u.getAdresse(), u.getDateNaissance(), u.getCreeLe(), u.getModifieLe());
    }

    public record MiseAJourProfil(@Size(max=100) String prenom, @Size(max=100) String nom,
            @Size(max=30) String telephone, @Size(max=255) String adresse, LocalDate dateNaissance) {}
            
    public record UtilisateurDto(UUID id, String keycloakId, @Email String email, String prenom, String nom,
            String telephone, String adresse, LocalDate dateNaissance, Instant creeLe, Instant modifieLe) {}
    @ResponseStatus(HttpStatus.NOT_FOUND)
    static class UtilisateurAbsentException extends RuntimeException {}
}
