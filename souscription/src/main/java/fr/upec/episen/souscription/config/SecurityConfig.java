package fr.upec.episen.souscription.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security rules of the souscription service (same base as utilisateur).
 * - Health endpoints are public: Kubernetes probes must reach them without a token.
 * - /interne/** is open: service-to-service calls inside the cluster
 *   (http://souscription:8080/interne/...), e.g. the access control of use case 1.
 *   KNOWN LIMIT: the Kong Ingress covers the whole /api/souscription prefix, so these
 *   routes are also reachable from outside as /api/souscription/interne/... until the
 *   gateway blocks that path (planned on the infrastructure side). They only return
 *   a yes/no answer, never personal data.
 * - Every other endpoint needs a valid JWT issued by Keycloak.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health/**").permitAll()
                .requestMatchers("/interne/**").permitAll()
                .anyRequest().authenticated())
            // Validate the Keycloak token (public keys fetched from the JWK set URI)
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
            // Stateless REST API with tokens: no session, no CSRF protection needed
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
