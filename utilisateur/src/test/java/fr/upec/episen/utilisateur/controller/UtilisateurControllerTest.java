package fr.upec.episen.utilisateur.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

class UtilisateurControllerTest {
    private UtilisateurRepository repository;
    private MockMvc mvc;

    @BeforeEach void setUp() {
        repository = mock(UtilisateurRepository.class);
        mvc = MockMvcBuilders.standaloneSetup(new UtilisateurController(repository))
                .setCustomArgumentResolvers(new org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver()).build();
    }

    @Test void provisionneAuPremierAcces() throws Exception {
        var jwt = org.springframework.security.oauth2.jwt.Jwt.withTokenValue("token").header("alg", "none")
                .subject("kc-1").claim("email", "a@example.org").claim("given_name", "Ada")
                .claim("family_name", "Lovelace").build();

        when(repository.findByKeycloakId("kc-1")).thenReturn(Optional.empty());

        when(repository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));

        mvc.perform(get("/utilisateurs/moi")).andExpect(r -> assertEquals(200, r.getResponse().getStatus()))
                .andExpect(r -> assertTrue(r.getResponse().getContentAsString().contains("a@example.org")));
        verify(repository).save(any(Utilisateur.class));
    }

    @Test void modifieProfil() throws Exception {
        Utilisateur u = new Utilisateur("kc-1", "a@example.org", "Ada", "Lovelace");

        when(repository.findByKeycloakId("kc-1")).thenReturn(Optional.of(u));

        when(repository.save(u)).thenReturn(u);
        
        var jwt = org.springframework.security.oauth2.jwt.Jwt.withTokenValue("token").header("alg", "none").subject("kc-1").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
        mvc.perform(put("/utilisateurs/moi").contentType("application/json")
                .content("{\"prenom\":\"Augusta\",\"nom\":\"Lovelace\",\"telephone\":\"123\",\"adresse\":\"Paris\",\"dateNaissance\":\"1815-12-10\"}"))
                .andExpect(r -> assertEquals(200, r.getResponse().getStatus()));
        assertEquals("Augusta", u.getPrenom());
        assertEquals(LocalDate.of(1815, 12, 10), u.getDateNaissance());
    }

    @Test void retourneProfilInterneOu404() throws Exception {
        when(repository.findByKeycloakId("kc-1")).thenReturn(Optional.of(new Utilisateur("kc-1", "a@example.org", null, null)));
        mvc.perform(get("/interne/utilisateurs/kc-1")).andExpect(r -> assertEquals(200, r.getResponse().getStatus()));
        when(repository.findByKeycloakId("absent")).thenReturn(Optional.empty());
        mvc.perform(get("/interne/utilisateurs/absent")).andExpect(r -> assertEquals(404, r.getResponse().getStatus()));
    }
}
