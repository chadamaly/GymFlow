package fr.upec.episen.qrcode.orchestration;

import fr.upec.episen.qrcode.acces.Decision;
import fr.upec.episen.qrcode.acces.JournalAcces;
import fr.upec.episen.qrcode.acces.JournalAccesRepository;
import fr.upec.episen.qrcode.acces.Motif;
import fr.upec.episen.qrcode.jeton.Empreintes;
import fr.upec.episen.qrcode.jeton.JetonService;
import fr.upec.episen.qrcode.jeton.QrJeton;
import fr.upec.episen.qrcode.jeton.QrJetonRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.ResourceAccessException;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * POST /acces/verifier (no JWT): every decision path, the fail-closed rule and the access log.
 * souscription and reservation are replaced by Mockito mocks.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ControleAccesTest {

    private static final String USAGER = "u-acces";
    private static final String SALLE = "salle-paris-1";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JetonService jetonService;

    @Autowired
    private QrJetonRepository jetons;

    @Autowired
    private JournalAccesRepository journal;

    @MockitoBean
    private AbonnementClient abonnementClient;

    @MockitoBean
    private ReservationClient reservationClient;

    private String jeton;

    @BeforeEach
    void unJetonValide() {
        jeton = jetonService.emettre(USAGER).jeton();
    }

    @Test
    void toutOkAutorise() throws Exception {
        abonnementActif(true);
        reservationEnCours(true);

        verifier(jeton).andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("AUTORISE"))
                .andExpect(jsonPath("$.motif").value("OK"));

        dernierJournal(USAGER, Decision.AUTORISE, Motif.OK);
    }

    @Test
    void abonnementInactifRefuse() throws Exception {
        abonnementActif(false);
        reservationEnCours(true);

        verifier(jeton).andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("REFUSE"))
                .andExpect(jsonPath("$.motif").value("SUBSCRIPTION_INACTIVE"));

        dernierJournal(USAGER, Decision.REFUSE, Motif.SUBSCRIPTION_INACTIVE);
    }

    @Test
    void pasDeReservationRefuse() throws Exception {
        abonnementActif(true);
        reservationEnCours(false);

        verifier(jeton).andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("REFUSE"))
                .andExpect(jsonPath("$.motif").value("NO_BOOKING"));

        dernierJournal(USAGER, Decision.REFUSE, Motif.NO_BOOKING);
    }

    @Test
    void jetonInconnuRefuseEtJournaliseSansUsager() throws Exception {
        verifier("jeton-qui-n-existe-pas").andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("REFUSE"))
                .andExpect(jsonPath("$.motif").value("QR_EXPIRED"));

        dernierJournal(null, Decision.REFUSE, Motif.QR_EXPIRED);
        verifyNoInteractions(abonnementClient, reservationClient);   // no useless remote call
    }

    @Test
    void jetonExpireRefuse() throws Exception {
        Instant passe = Instant.now().minusSeconds(120);
        jetons.saveAndFlush(new QrJeton(USAGER, Empreintes.sha256("jeton-expire"), passe, passe.plusSeconds(60)));

        verifier("jeton-expire").andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("REFUSE"))
                .andExpect(jsonPath("$.motif").value("QR_EXPIRED"));

        dernierJournal(null, Decision.REFUSE, Motif.QR_EXPIRED);
        verifyNoInteractions(abonnementClient, reservationClient);
    }

    @Test
    void serviceEnErreurRefuseParDefaut() throws Exception {
        when(abonnementClient.estActif(anyString(), any()))
                .thenThrow(new ResourceAccessException("souscription injoignable"));
        reservationEnCours(true);

        verifier(jeton).andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("REFUSE"))
                .andExpect(jsonPath("$.motif").value("SERVICE_INDISPONIBLE"));

        dernierJournal(USAGER, Decision.REFUSE, Motif.SERVICE_INDISPONIBLE);
    }

    @Test
    void serviceTropLentRefuseDansLeDelai() throws Exception {
        abonnementActif(true);
        when(reservationClient.aUneReservationEnCours(anyString(), anyString(), any())).thenAnswer(i -> {
            Thread.sleep(5_000);   // longer than gymflow.acces.delai-max (2 s)
            return true;
        });

        long debut = System.nanoTime();
        verifier(jeton).andExpect(status().isOk())
                .andExpect(jsonPath("$.decision").value("REFUSE"))
                .andExpect(jsonPath("$.motif").value("SERVICE_INDISPONIBLE"));

        assertThat(Duration.ofNanos(System.nanoTime() - debut)).isLessThan(Duration.ofMillis(4_000));
        dernierJournal(USAGER, Decision.REFUSE, Motif.SERVICE_INDISPONIBLE);
    }

    @Test
    void unNonCertainPrimeSurUnePanne() throws Exception {
        abonnementActif(false);
        when(reservationClient.aUneReservationEnCours(anyString(), anyString(), any()))
                .thenThrow(new ResourceAccessException("reservation injoignable"));

        verifier(jeton).andExpect(jsonPath("$.motif").value("SUBSCRIPTION_INACTIVE"));
    }

    @Test
    void unJetonNOuvreQuUneFois() throws Exception {
        abonnementActif(true);
        reservationEnCours(true);

        verifier(jeton).andExpect(jsonPath("$.decision").value("AUTORISE"));
        verifier(jeton).andExpect(jsonPath("$.decision").value("REFUSE"))
                .andExpect(jsonPath("$.motif").value("QR_EXPIRED"));
    }

    @Test
    void unRefusNeConsommePasLeJeton() throws Exception {
        abonnementActif(true);
        reservationEnCours(false);
        verifier(jeton).andExpect(jsonPath("$.motif").value("NO_BOOKING"));

        reservationEnCours(true);   // the member books a slot, then scans the same QR again
        verifier(jeton).andExpect(jsonPath("$.decision").value("AUTORISE"));
    }

    @Test
    void chaqueDecisionEstJournalisee() throws Exception {
        abonnementActif(true);
        reservationEnCours(true);
        long avant = journal.count();

        verifier(jeton);
        verifier("inconnu");
        verifier(jeton);

        assertThat(journal.count()).isEqualTo(avant + 3);
    }

    @Test
    void demandeIncompleteEst400() throws Exception {
        mvc.perform(post("/acces/verifier").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"jeton\":\"abc\"}"))
                .andExpect(status().isBadRequest());
    }

    // ---------- helpers ----------

    private void abonnementActif(boolean actif) {
        when(abonnementClient.estActif(eq(USAGER), any())).thenReturn(actif);
    }

    private void reservationEnCours(boolean enCours) {
        when(reservationClient.aUneReservationEnCours(eq(USAGER), eq(SALLE), any())).thenReturn(enCours);
    }

    private org.springframework.test.web.servlet.ResultActions verifier(String jetonQr) throws Exception {
        return mvc.perform(post("/acces/verifier").contentType(MediaType.APPLICATION_JSON)
                .content("{\"jeton\":\"" + jetonQr + "\",\"salleId\":\"" + SALLE + "\"}"));
    }

    private void dernierJournal(String usagerId, Decision decision, Motif motif) {
        List<JournalAcces> lignes = journal.findAll();
        assertThat(lignes).isNotEmpty();
        JournalAcces derniere = lignes.stream()
                .max(java.util.Comparator.comparing(JournalAcces::getHorodatage))
                .orElseThrow();
        assertThat(derniere.getUsagerId()).isEqualTo(usagerId);
        assertThat(derniere.getSalleId()).isEqualTo(SALLE);
        assertThat(derniere.getDecision()).isEqualTo(decision);
        assertThat(derniere.getMotif()).isEqualTo(motif);
    }
}
