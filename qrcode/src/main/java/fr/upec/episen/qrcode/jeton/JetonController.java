package fr.upec.episen.qrcode.jeton;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/**
 * QR code shown by the member's phone. Public URL: GET /api/qrcode/acces/qr (JWT required).
 * The member is the "sub" claim of the Keycloak token.
 */
@RestController
public class JetonController {

    private final JetonService jetonService;
    private final QrImageGenerateur imageGenerateur;
    private final QrProperties proprietes;

    public JetonController(JetonService jetonService, QrImageGenerateur imageGenerateur, QrProperties proprietes) {
        this.jetonService = jetonService;
        this.imageGenerateur = imageGenerateur;
        this.proprietes = proprietes;
    }

    @GetMapping("/acces/qr")
    public ResponseEntity<QrReponse> genererQr(@AuthenticationPrincipal Jwt jwt) {
        JetonService.JetonEmis emis = jetonService.emettre(jwt.getSubject());
        String png = imageGenerateur.pngBase64(emis.jeton(), proprietes.tailleImage());
        // A new token on every call: never cache this answer
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new QrReponse(emis.jeton(), emis.expireLe(), png));
    }

    /** {@code qrPngBase64}: PNG image of the QR code, base64-encoded (display: data:image/png;base64,...). */
    public record QrReponse(String jeton, Instant expireLe, String qrPngBase64) {
    }
}
