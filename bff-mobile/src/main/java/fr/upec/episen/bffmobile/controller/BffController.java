package fr.upec.episen.bffmobile.controller;

import fr.upec.episen.bffmobile.client.CoreUsagerClient;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/bff/mobile")
public class BffController {

    private final CoreUsagerClient client;

    public BffController(CoreUsagerClient c) {
        client = c;
    }

    private String token(Jwt j) {
        return j.getTokenValue();
    }

    @GetMapping("/moi")
    public Object moi(@AuthenticationPrincipal Jwt j) {
        return client.get("/core/usagers/moi", token(j));
    }

    @PutMapping("/moi")
    public Object modifier(@AuthenticationPrincipal Jwt j, @Valid @RequestBody Object body) {
        return client.put("/core/usagers/moi", token(j), body);
    }

    @PostMapping("/moi/abonnements")
    public Object abonnement(@AuthenticationPrincipal Jwt j, @Valid @RequestBody Object body) {
        return client.post("/core/usagers/moi/abonnements", token(j), body);
    }

    @GetMapping("/moi/reservations")
    public Object reservations(@AuthenticationPrincipal Jwt j) {
        return client.get("/core/usagers/moi/reservations", token(j));
    }

    @PostMapping("/moi/reservations")
    public Object reserver(@AuthenticationPrincipal Jwt j, @Valid @RequestBody Object body) {
        return client.post("/core/usagers/moi/reservations", token(j), body);
    }

    @GetMapping("/moi/qr")
    public ResponseEntity<Object> qr(@AuthenticationPrincipal Jwt j) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(client.get("/core/usagers/moi/qr", token(j)));
    }
}
