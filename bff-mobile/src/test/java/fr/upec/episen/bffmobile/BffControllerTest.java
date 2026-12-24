package fr.upec.episen.bffmobile;

import fr.upec.episen.bffmobile.client.CoreUsagerClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class BffControllerTest {
    @Autowired
    MockMvc mvc;
    @MockitoBean
    CoreUsagerClient client;

    @Test
    void routeRelaye() throws Exception {
        when(client.get("/core/usagers/moi", "test-token")).thenReturn(java.util.Map.of("email", "a@b.c"));
        mvc.perform(get("/bff/mobile/moi")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt()
                        .jwt(j -> j.tokenValue("test-token"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("a@b.c"));
        verify(client).get("/core/usagers/moi", "test-token");
    }

    @Test
    void healthPublicEtRouteProtegee() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
        mvc.perform(get("/bff/mobile/moi")).andExpect(status().isUnauthorized());
    }

    @Test
    void qrSansCache() throws Exception {
        when(client.get("/core/usagers/moi/qr", "test-token")).thenReturn(java.util.Map.of("qrCode", "abc"));
        mvc.perform(get("/bff/mobile/moi/qr")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt()
                        .jwt(j -> j.tokenValue("test-token"))))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", org.hamcrest.Matchers.containsString("no-store")));
        verify(client).get("/core/usagers/moi/qr", "test-token");
    }
}
