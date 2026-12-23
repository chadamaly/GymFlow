package fr.upec.episen.souscription.abonnement;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AbonnementControllerTest {

    private static final Instant MAINTENANT = Instant.parse("2026-12-20T10:00:00Z");
    private static final Duration JOUR = Duration.ofDays(1);

    @Autowired
    private MockMvc mvc;

    @Autowired
    private AbonnementRepository repository;

    // ---------- GET /interne/abonnements/actif (no token) ----------

    @Test
    void interneActif() throws Exception {
        repository.saveAndFlush(new Abonnement("u-actif", "MENSUEL", MAINTENANT.minus(JOUR), MAINTENANT.plus(JOUR)));

        mvc.perform(get("/interne/abonnements/actif")
                        .param("usagerId", "u-actif").param("instant", MAINTENANT.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actif").value(true));
    }

    @Test
    void interneExpire() throws Exception {
        repository.saveAndFlush(new Abonnement("u-expire", "MENSUEL",
                MAINTENANT.minus(JOUR.multipliedBy(30)), MAINTENANT.minus(JOUR)));

        mvc.perform(get("/interne/abonnements/actif")
                        .param("usagerId", "u-expire").param("instant", MAINTENANT.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actif").value(false));
    }

    @Test
    void interneSuspendu() throws Exception {
        Abonnement suspendu = new Abonnement("u-suspendu", "MENSUEL", MAINTENANT.minus(JOUR), MAINTENANT.plus(JOUR));
        suspendu.suspendre();
        repository.saveAndFlush(suspendu);

        mvc.perform(get("/interne/abonnements/actif")
                        .param("usagerId", "u-suspendu").param("instant", MAINTENANT.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actif").value(false));
    }

    @Test
    void interneUsagerInconnu() throws Exception {
        mvc.perform(get("/interne/abonnements/actif").param("usagerId", "personne"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.actif").value(false));
    }

    @Test
    void interneSansUsagerIdEst400() throws Exception {
        mvc.perform(get("/interne/abonnements/actif")).andExpect(status().isBadRequest());
    }

    // ---------- Routes protected by the JWT ----------

    @Test
    void routesProtegeesSansJeton401() throws Exception {
        mvc.perform(post("/abonnements").contentType(MediaType.APPLICATION_JSON).content("{\"formule\":\"MENSUEL\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/abonnements/moi")).andExpect(status().isUnauthorized());
    }

    @Test
    void creerPuisLirePuisVerifierActif() throws Exception {
        mvc.perform(post("/abonnements").with(jwt().jwt(j -> j.subject("u-demo")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"formule\":\"MENSUEL\",\"dureeJours\":30}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usagerId").value("u-demo"))
                .andExpect(jsonPath("$.statut").value("ACTIF"));

        mvc.perform(get("/abonnements/moi").with(jwt().jwt(j -> j.subject("u-demo"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].formule").value("MENSUEL"));

        // the subscription is created "now": the internal check without instant sees it
        mvc.perform(get("/interne/abonnements/actif").param("usagerId", "u-demo"))
                .andExpect(jsonPath("$.actif").value(true));

        // the usagerId comes from the token, never from the request body
        assertThat(repository.findByUsagerIdOrderByDateFinDesc("u-demo")).hasSize(1);
    }

    @Test
    void creerAvecFormuleVideEst400() throws Exception {
        mvc.perform(post("/abonnements").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"formule\":\"\"}"))
                .andExpect(status().isBadRequest());
    }
}
