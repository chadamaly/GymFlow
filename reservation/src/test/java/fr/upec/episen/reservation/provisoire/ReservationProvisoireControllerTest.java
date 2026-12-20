package fr.upec.episen.reservation.provisoire;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** TEMPORARY endpoint of use case 1 (web layer only: no database needed). */
@WebMvcTest(ReservationProvisoireController.class)
class ReservationProvisoireControllerTest {

    @Autowired
    private MockMvc mvc;

    @BeforeEach
    void vider() throws Exception {
        mvc.perform(delete("/reservations/provisoires")).andExpect(status().isNoContent());
    }

    @Test
    void creneauEnCoursDansLaBonneSalle() throws Exception {
        reserver("u-1", "salle-1", "2026-12-20T10:00:00Z");

        enCours("u-1", "salle-1", "2026-12-20T10:00:00Z").andExpect(jsonPath("$.reservee").value(true));
        enCours("u-1", "salle-1", "2026-12-20T10:59:59Z").andExpect(jsonPath("$.reservee").value(true));
    }

    @Test
    void horsCreneauAutreSalleOuAutreUsager() throws Exception {
        reserver("u-1", "salle-1", "2026-12-20T10:00:00Z");

        enCours("u-1", "salle-1", "2026-12-20T11:00:00Z").andExpect(jsonPath("$.reservee").value(false)); // end excluded
        enCours("u-1", "salle-1", "2026-12-20T09:59:59Z").andExpect(jsonPath("$.reservee").value(false));
        enCours("u-1", "salle-2", "2026-12-20T10:30:00Z").andExpect(jsonPath("$.reservee").value(false));
        enCours("u-2", "salle-1", "2026-12-20T10:30:00Z").andExpect(jsonPath("$.reservee").value(false));
    }

    @Test
    void sansDebutLeCreneauCommenceMaintenant() throws Exception {
        mvc.perform(post("/reservations/provisoires").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usagerId\":\"u-3\",\"salleId\":\"salle-1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("ACCES_LIBRE"));

        mvc.perform(get("/reservations/en-cours").param("usagerId", "u-3").param("salleId", "salle-1"))
                .andExpect(jsonPath("$.reservee").value(true));
        mvc.perform(get("/reservations/provisoires")).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void demandeIncompleteEst400() throws Exception {
        mvc.perform(post("/reservations/provisoires").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usagerId\":\"u-1\"}"))
                .andExpect(status().isBadRequest());
    }

    private void reserver(String usagerId, String salleId, String debut) throws Exception {
        mvc.perform(post("/reservations/provisoires").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"usagerId\":\"%s\",\"salleId\":\"%s\",\"debut\":\"%s\"}"
                                .formatted(usagerId, salleId, debut)))
                .andExpect(status().isCreated());
    }

    private org.springframework.test.web.servlet.ResultActions enCours(String usagerId, String salleId, String instant)
            throws Exception {
        return mvc.perform(get("/reservations/en-cours")
                        .param("usagerId", usagerId).param("salleId", salleId).param("instant", instant))
                .andExpect(status().isOk());
    }
}
