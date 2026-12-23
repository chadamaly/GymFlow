package fr.upec.episen.qrcode.orchestration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Called by the entrance scanner. Public URL: POST /api/qrcode/acces/verifier.
 * No JWT: the QR token itself is the proof (random, 60 s lifetime), and every attempt is logged.
 *
 * <p>Always answers 200 with {decision, motif}, also for a refusal: the check itself worked,
 * refusing is a normal business answer. 401/403 stay reserved for "this caller is not allowed"
 * (gateway, future scanner authentication) and 5xx for "qrcode itself failed", so the scanner
 * never confuses "member refused" with "scanner rejected" or "system down".
 */
@RestController
public class ControleAccesController {

    private final ControleAccesService service;

    public ControleAccesController(ControleAccesService service) {
        this.service = service;
    }

    @PostMapping("/acces/verifier")
    public ControleAccesService.Resultat verifier(@Valid @RequestBody DemandeVerification demande) {
        return service.verifier(demande.jeton(), demande.salleId());
    }

    public record DemandeVerification(@NotBlank @Size(max = 64) String jeton,
                                      @NotBlank @Size(max = 64) String salleId) {
    }
}
