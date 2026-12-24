package com.edgareldy.springrabbitmqtutorial.integration.support;

import com.edgareldy.springrabbitmqtutorial.common.dto.ApiResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.time.Duration;

/**
 * Minimal JSON-over-HTTP client used to drive order-service and inventory-service as true
 * black boxes, exactly the way a real caller would: plain {@code java.net.http.HttpClient}
 * plus Jackson, no RestAssured or WebClient dependency added just for this one module. Every
 * response body is parsed against {@code common-lib}'s {@link ApiResponse}, the one envelope
 * both services' controllers always return, with the payload itself left as a generic
 * {@link JsonNode} since each endpoint's {@code data} shape is that service's own DTO, which
 * this module never depends on. One instance is created per service base URL (the two ports
 * Testcontainers exposes for {@code docker-compose.it.yml}).
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
public class HttpApiClient {

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private final String baseUrl;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public HttpApiClient(String baseUrl) {
        this.baseUrl = baseUrl;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(REQUEST_TIMEOUT)
                .build();
        // ApiResponse<T>.timestamp() is a java.time.Instant: a plain ObjectMapper has no
        // built-in handler for it, since this module never pulls in spring-boot-starter-web
        // (which would register this module automatically).
        this.objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    }

    public HttpJsonResponse post(String path, Object requestBody, String bearerToken) {
        return send(requestBuilder(path, bearerToken)
                .POST(BodyPublishers.ofString(writeJson(requestBody))));
    }

    public HttpJsonResponse get(String path, String bearerToken) {
        return send(requestBuilder(path, bearerToken).GET());
    }

    private HttpRequest.Builder requestBuilder(String path, String bearerToken) {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json");
        if (bearerToken != null) {
            builder.header("Authorization", "Bearer " + bearerToken);
        }
        return builder;
    }

    private HttpJsonResponse send(HttpRequest.Builder builder) {
        try {
            HttpResponse<String> response = httpClient.send(builder.build(), BodyHandlers.ofString());
            ApiResponse<JsonNode> body = response.body() == null || response.body().isBlank()
                    ? ApiResponse.error("Empty response body")
                    : readApiResponse(response.body());
            return new HttpJsonResponse(response.statusCode(), body);
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("HTTP call to " + builder.build().uri() + " failed", e);
        }
    }

    private ApiResponse<JsonNode> readApiResponse(String json) throws IOException {
        return objectMapper.readValue(
                json, objectMapper.getTypeFactory().constructParametricType(ApiResponse.class, JsonNode.class));
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (IOException e) {
            throw new IllegalStateException("Could not serialize request body " + value, e);
        }
    }
}
