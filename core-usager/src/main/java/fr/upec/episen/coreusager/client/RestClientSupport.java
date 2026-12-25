package fr.upec.episen.coreusager.client;

import org.springframework.web.client.RestClient;

abstract class RestClientSupport {
    private final RestClient restClient;
    RestClientSupport(RestClient.Builder builder, String baseUrl) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }
    protected RestClient.RequestHeadersSpec<?> get(String path, String token) {
        return restClient.get().uri(path).header("Authorization", "Bearer " + token);
    }
    protected RestClient.RequestBodySpec post(String path, String token) {
        return restClient.post().uri(path).header("Authorization", "Bearer " + token);
    }
    protected RestClient.RequestBodySpec put(String path, String token) {
        return restClient.put().uri(path).header("Authorization", "Bearer " + token);
    }
}
