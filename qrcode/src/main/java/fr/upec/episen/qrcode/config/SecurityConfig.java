package fr.upec.episen.qrcode.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security rules of the qrcode service (same base as utilisateur).
 * - Health endpoints are public: Kubernetes probes must reach them without a token.
 * - POST /acces/verifier is public (entrance scanner).
 * - Every other endpoint needs a valid JWT issued by Keycloak (e.g. GET /acces/qr).
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health/**").permitAll()
                // Entrance scanner: no JWT, the QR token itself is the proof (see ControleAccesController).
                // Scanner authentication (Keycloak client or Kong key) is planned for a later version.
                .requestMatchers(HttpMethod.POST, "/acces/verifier").permitAll()
                .anyRequest().authenticated())
            // Validate the Keycloak token (public keys fetched from the JWK set URI)
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
            // Stateless REST API with tokens: no session, no CSRF protection needed
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
