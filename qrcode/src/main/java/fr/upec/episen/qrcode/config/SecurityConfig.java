package fr.upec.episen.qrcode.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Security rules of the qrcode service (same base as utilisateur).
 * - Health endpoints are public: Kubernetes probes must reach them without a token.
 * - POST /acces/verifier (entrance scanner): needs a scanner JWT with the realm role
 *   gymflow.borne.role when gymflow.borne.authentification=true, public otherwise.
 * - Every other endpoint needs a valid JWT issued by Keycloak (e.g. GET /acces/qr, member token).
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, BorneProperties borne) throws Exception {
        http
            .authorizeHttpRequests(auth -> {
                auth.requestMatchers("/actuator/health/**").permitAll();
                if (borne.authentification()) {
                    // Only a scanner service account may ask whether the door opens
                    auth.requestMatchers(HttpMethod.POST, "/acces/verifier").hasRole(borne.role());
                } else {
                    // Scanner without a Keycloak client yet: the QR token itself is the only proof
                    auth.requestMatchers(HttpMethod.POST, "/acces/verifier").permitAll();
                }
                auth.anyRequest().authenticated();
            })
            // Validate the Keycloak token (public keys fetched from the JWK set URI)
            .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakConverter())))
            // Stateless REST API with tokens: no session, no CSRF protection needed
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(csrf -> csrf.disable());
        return http.build();
    }

    /** Scopes (SCOPE_x, Spring default) plus Keycloak realm roles (realm_access.roles -> ROLE_x). */
    static Converter<Jwt, AbstractAuthenticationToken> keycloakConverter() {
        JwtGrantedAuthoritiesConverter scopes = new JwtGrantedAuthoritiesConverter();
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            Collection<GrantedAuthority> droits = new ArrayList<>(scopes.convert(jwt));
            droits.addAll(rolesDuRealm(jwt));
            return droits;
        });
        return converter;
    }

    static List<GrantedAuthority> rolesDuRealm(Jwt jwt) {
        if (!(jwt.getClaims().get("realm_access") instanceof Map<?, ?> realmAccess)
                || !(realmAccess.get("roles") instanceof Collection<?> roles)) {
            return List.of();
        }
        return roles.stream()
                .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                .toList();
    }
}
