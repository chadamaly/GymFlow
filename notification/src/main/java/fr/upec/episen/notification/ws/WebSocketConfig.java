package fr.upec.episen.notification.ws;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer, WebMvcConfigurer {

    private final NotificationSocketHandler handler;

    public WebSocketConfig(NotificationSocketHandler handler) {
        this.handler = handler;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        // Origines ouvertes : le portail est servi par le meme hote, derriere Kong (a restreindre en production)
        registry.addHandler(handler, "/ws/notifications").setAllowedOriginPatterns("*");
    }

    /** /portail-pro/ affiche la page du portail (le portail pro minimal est servi par ce service). */
    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/portail-pro/").setViewName("forward:/portail-pro/index.html");
    }
}
