package fr.upec.episen.qrcode.jeton;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * QR-code token settings (gymflow.qr.*).
 *
 * @param dureeVie  lifetime of a token: short, so that a screenshot is quickly useless
 * @param tailleImage width = height of the PNG image, in pixels
 */
@ConfigurationProperties("gymflow.qr")
public record QrProperties(@DefaultValue("120s") Duration dureeVie,
                           @DefaultValue("300") int tailleImage) {
}
