package fr.upec.episen.qrcode.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Authentication of the entrance scanners (gymflow.borne.*).
 *
 * A scanner is a machine, not a member: it gets its own JWT from Keycloak with the client
 * credentials grant (a confidential client with a service account), and that account holds
 * the realm role {@code role}. Kong checks the token first; the service checks it again
 * (defence in depth, in case a request reaches the pod without going through Kong).
 *
 * @param authentification true: POST /acces/verifier needs a JWT with the scanner role;
 *                         false: the endpoint stays public (until the Keycloak client exists
 *                         in the cluster realm). In K3s: GYMFLOW_BORNE_AUTHENTIFICATION=true
 * @param role             realm role given to the scanner service accounts
 */
@ConfigurationProperties("gymflow.borne")
public record BorneProperties(@DefaultValue("false") boolean authentification,
                              @DefaultValue("borne") String role) {
}
