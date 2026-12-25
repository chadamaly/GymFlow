package fr.upec.episen.bffusager.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class CoreUsagerClient {
    private final RestClient rest;

    public CoreUsagerClient(RestClient.Builder builder, @Value("${clients.core-usager.url}") String url) {
        rest = builder.baseUrl(url).build();
    }

    public Object get(String path, String token) {
        return rest.get().uri(path).header("Authorization", "Bearer " + token).retrieve().body(Object.class);
    }

    public Object post(String path, String token, Object body) {
        return rest.post().uri(path).header("Authorization", "Bearer " + token).body(body).retrieve()
                .body(Object.class);
    }

    public Object put(String path, String token, Object body) {
        return rest.put().uri(path).header("Authorization", "Bearer " + token).body(body).retrieve().body(Object.class);
    }
}
