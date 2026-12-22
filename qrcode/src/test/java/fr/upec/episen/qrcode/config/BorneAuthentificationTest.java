package fr.upec.episen.qrcode.config;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Who may call POST /acces/verifier, with and without scanner authentication. */
class BorneAuthentificationTest {

    private static MockHttpServletRequestBuilder scan() {
        return post("/acces/verifier").contentType(MediaType.APPLICATION_JSON)
                .content("{\"jeton\":\"qr-inconnu\",\"salleId\":\"salle-1\"}");
    }

    @Nested
    @SpringBootTest(properties = "gymflow.borne.authentification=true")
    @AutoConfigureMockMvc
    @ActiveProfiles("test")
    class AuthentificationActivee {

        @Autowired
        MockMvc mvc;

        @Test
        void sansJetonRefuse() throws Exception {
            mvc.perform(scan()).andExpect(status().isUnauthorized());
        }

        @Test
        void jetonUsagerSansRoleBorneInterdit() throws Exception {
            mvc.perform(scan().with(jwt().jwt(j -> j.subject("un-usager"))))
                    .andExpect(status().isForbidden());
        }

        @Test
        void jetonBorneAccepte() throws Exception {
            mvc.perform(scan().with(jwt().jwt(j -> j.subject("service-account-borne"))
                            .authorities(new SimpleGrantedAuthority("ROLE_borne"))))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.decision").value("REFUSE"))
                    .andExpect(jsonPath("$.motif").value("QR_EXPIRED"));
        }
    }

    @Nested
    @SpringBootTest
    @AutoConfigureMockMvc
    @ActiveProfiles("test")
    class AuthentificationDesactivee {

        @Autowired
        MockMvc mvc;

        @Test
        void scanSansJetonToujoursPossible() throws Exception {
            mvc.perform(scan()).andExpect(status().isOk());
        }
    }

    @Test
    void rolesDuRealmKeycloakDeviennentDesRolesSpring() {
        Jwt jeton = Jwt.withTokenValue("t").header("alg", "RS256")
                .claim("realm_access", Map.of("roles", List.of("borne", "offline_access")))
                .build();

        assertThat(SecurityConfig.rolesDuRealm(jeton)).extracting(GrantedAuthority::getAuthority)
                .containsExactly("ROLE_borne", "ROLE_offline_access");
    }

    @Test
    void jetonSansRealmAccessNaAucunRole() {
        Jwt jeton = Jwt.withTokenValue("t").header("alg", "RS256").claim("sub", "x").build();

        assertThat(SecurityConfig.rolesDuRealm(jeton)).isEmpty();
    }
}
