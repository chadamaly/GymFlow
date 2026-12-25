package fr.upec.episen.utilisateur.config;

import org.junit.jupiter.api.Test;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

class SecurityConfigTest {
    @RestController static class HealthController {
        @GetMapping("/actuator/health") String health() { return "UP"; }
    }
    @org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
    @org.springframework.context.annotation.Configuration
    static class TestSecurityBootstrap {}
    @Test void healthAccessibleSansToken() throws Exception {
        var context = new org.springframework.context.annotation.AnnotationConfigApplicationContext();
        context.registerBean(org.springframework.security.oauth2.jwt.JwtDecoder.class,
                () -> token -> org.springframework.security.oauth2.jwt.Jwt.withTokenValue(token).header("alg", "none").subject("test").build());
        context.register(TestSecurityBootstrap.class, SecurityConfig.class, HealthController.class);
        context.refresh();
        var chain = context.getBean(SecurityFilterChain.class);
        MockMvc mvc = MockMvcBuilders.standaloneSetup(new HealthController())
                .addFilters(new org.springframework.security.web.FilterChainProxy(java.util.List.of(chain))).build();
        mvc.perform(get("/actuator/health")).andExpect(r -> assertEquals(200, r.getResponse().getStatus()));
        context.close();
    }
}
