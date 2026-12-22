package fr.upec.episen.souscription;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Deployment contract (infra/README.md section 9): the context starts with the Flyway schema
 * (Hibernate validates it), health is public, everything else needs a Keycloak JWT.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SouscriptionApplicationTests {

    @Autowired
    private MockMvc mvc;

    @Test
    void contextLoads() {
    }

    @Test
    void sondesKubernetesSansJeton() throws Exception {
        mvc.perform(get("/actuator/health/liveness")).andExpect(status().isOk());
        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());
    }

    @Test
    void santeGlobaleUpSansJeton() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void autreEndpointSansJetonRefuse() throws Exception {
        mvc.perform(get("/nimporte-quoi")).andExpect(status().isUnauthorized());
    }

    @Test
    void autreEndpointAvecJetonPasseLaSecurite() throws Exception {
        // 404 and not 401: the token is accepted, the endpoint simply does not exist yet
        mvc.perform(get("/nimporte-quoi").with(jwt())).andExpect(status().isNotFound());
    }
}
