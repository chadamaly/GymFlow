package fr.upec.episen.coreusager.controller;

import fr.upec.episen.coreusager.client.*;
import fr.upec.episen.coreusager.dto.*;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClientException;
import java.util.List;

@RestController
@RequestMapping("/core/usagers")
public class CoreUsagerController {

    private final UtilisateurClient utilisateur; 
    private final SouscriptionClient souscription;
    private final ReservationClient reservation; 
    private final QrcodeClient qrcode;

    public CoreUsagerController(UtilisateurClient u,SouscriptionClient s,ReservationClient r,QrcodeClient q){
        utilisateur=u;
        souscription=s;
        reservation=r;
        qrcode=q;
    } 
    
    private String token(Jwt jwt){
        return jwt.getTokenValue();
    }
    
    @GetMapping("/moi") 
    public UsagerResumeDto moi(@AuthenticationPrincipal Jwt jwt){

        String t=token(jwt); ProfilDto p=utilisateur.moi(t);
        List<AbonnementDto> a=safe(()->souscription.moi(t)); 
        List<ReservationDto> r=safe(()->reservation.provisoires(t));
        return new UsagerResumeDto(p,a,r);
    }

    @PutMapping("/moi") 
    public ProfilDto modifier(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ProfilMiseAJour d){
        return utilisateur.modifier(token(jwt),d);
    }

    @PostMapping("/moi/abonnements") 
    public AbonnementDto abonnement(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody NouvelAbonnement d){
        return souscription.creer(token(jwt),d);
    }

    @GetMapping("/moi/reservations") 
    public List<ReservationDto> reservations(@AuthenticationPrincipal Jwt jwt){
        return reservation.provisoires(token(jwt));
    }

    @PostMapping("/moi/reservations") 
    public ReservationDto reserver(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody NouvelleReservation d){
        return reservation.creer(token(jwt),d);
    }
    
    @GetMapping("/moi/qr") public ResponseEntity<QrDto> qr(@AuthenticationPrincipal Jwt jwt){
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(qrcode.qr(token(jwt)));
    }
    
    private static <T> List<T> safe(java.util.function.Supplier<List<T>> action){
        try{
            return action.get();
        }catch(RestClientException ex){
            return List.of();
        }
    }
}
