package fr.upec.episen.qrcode.jeton;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /acces/qr, token storage and purge. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class JetonTest {

    private static final byte[] SIGNATURE_PNG = {(byte) 0x89, 'P', 'N', 'G'};

    @Autowired
    private MockMvc mvc;

    @Autowired
    private QrJetonRepository repository;

    @Autowired
    private JetonService jetonService;

    @Test
    void qrSansJeton401() throws Exception {
        mvc.perform(get("/acces/qr")).andExpect(status().isUnauthorized());
    }

    @Test
    void qrGenereStockeEmpreinteSeulement() throws Exception {
        Instant avant = Instant.now();
        MvcResult resultat = mvc.perform(get("/acces/qr").with(jwt().jwt(j -> j.subject("u-qr"))))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.jeton").isString())
                .andExpect(jsonPath("$.expireLe").isString())
                .andExpect(jsonPath("$.qrPngBase64").isString())
                .andReturn();

        String json = resultat.getResponse().getContentAsString();
        String jeton = com.jayway.jsonpath.JsonPath.read(json, "$.jeton");
        String png = com.jayway.jsonpath.JsonPath.read(json, "$.qrPngBase64");
        Instant expireLe = Instant.parse(com.jayway.jsonpath.JsonPath.read(json, "$.expireLe"));

        // 128 bits in base64url without padding = 22 characters
        assertThat(jeton).hasSize(22).matches("[A-Za-z0-9_-]+");
        // lifetime 2 min
        assertThat(Duration.between(avant, expireLe)).isBetween(Duration.ofSeconds(119), Duration.ofSeconds(121));
        // a real PNG image
        assertThat(Base64.getDecoder().decode(png)).startsWith(SIGNATURE_PNG);

        // only the SHA-256 fingerprint is stored, linked to the "sub" of the token
        QrJeton stocke = repository.findByEmpreinte(Empreintes.sha256(jeton)).orElseThrow();
        assertThat(stocke.getUsagerId()).isEqualTo("u-qr");
        assertThat(stocke.getEmpreinte()).hasSize(64).isNotEqualTo(jeton);
    }

    @Test
    void deuxAppelsDonnentDeuxJetonsDifferents() {
        assertThat(jetonService.emettre("u-1").jeton()).isNotEqualTo(jetonService.emettre("u-1").jeton());
    }

    @Test
    void jetonExpireNEstPasValide() {
        Instant passe = Instant.now().minusSeconds(120);
        repository.saveAndFlush(new QrJeton("u-2", Empreintes.sha256("vieux-jeton"), passe, passe.plusSeconds(60)));

        assertThat(jetonService.trouverValide("vieux-jeton", Instant.now())).isEmpty();
        assertThat(jetonService.trouverValide("vieux-jeton", passe.plusSeconds(30))).isPresent();
    }

    @Test
    void purgeSupprimeSeulementLesExpires() {
        Instant passe = Instant.now().minusSeconds(120);
        repository.saveAndFlush(new QrJeton("u-3", Empreintes.sha256("expire"), passe, passe.plusSeconds(60)));
        String valide = jetonService.emettre("u-3").jeton();

        assertThat(jetonService.purgerExpires()).isEqualTo(1);
        assertThat(repository.findByEmpreinte(Empreintes.sha256("expire"))).isEmpty();
        assertThat(repository.findByEmpreinte(Empreintes.sha256(valide))).isPresent();
    }
}
