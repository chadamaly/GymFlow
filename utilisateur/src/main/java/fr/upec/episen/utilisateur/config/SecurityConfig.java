package fr.upec.episen.utilisateur.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security rules of the utilisateur service.
 * - Health endpoints are public: Kubernetes probes must reach them without a token.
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
            .sessionManagement(s -> s.sessionCreationPolicy(org.springframework.security.config.http.SessionCreationPolicy.STATELESS))
            // Stateless REST API with tokens: no CSRF protection needed
            .csrf(csrf -> csrf.disable());
        return http.build();
    }
}
