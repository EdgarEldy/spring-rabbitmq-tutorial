package com.edgareldy.springrabbitmqtutorial.integration.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Optional;

/**
 * Thin wrapper over RabbitMQ's HTTP management API (the same API backing the management UI at
 * {@code http://localhost:15672}), used by {@code OrderInventoryIntegrationTest} for two things
 * a pure AMQP client cannot do from outside the broker's own process: read a queue's cumulative
 * {@code message_stats} counters (evidence a message reached a queue even once the
 * application's own listener has already consumed it) and force-close the specific connection
 * currently consuming from a queue, used as this test module's black box stand-in for pausing
 * a {@code @RabbitListener} container, which the application's test suite does instead through
 * {@code RabbitListenerEndpointRegistry} from inside the same JVM, not available here since
 * this test drives a separate process over the wire.
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
public class RabbitManagementClient {

    private static final String DEFAULT_VHOST = "%2F";
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private final String baseUrl;
    private final String authorizationHeader;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    public RabbitManagementClient(String baseUrl, String username, String password) {
        this.baseUrl = baseUrl;
        this.authorizationHeader = "Basic " + Base64.getEncoder()
                .encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
        this.httpClient = HttpClient.newBuilder().connectTimeout(REQUEST_TIMEOUT).build();
        this.objectMapper = new ObjectMapper();
    }

    public QueueMessageStats queueMessageStats(String queueName) {
        JsonNode queue = get("/api/queues/" + DEFAULT_VHOST + "/" + queueName);
        JsonNode stats = queue.path("message_stats");
        return new QueueMessageStats(stats.path("publish").asLong(0L), stats.path("ack").asLong(0L));
    }

    /**
     * Returns the management-visible name of the connection currently holding the consumer
     * subscribed to {@code queueName}, read from the queue's {@code consumer_details}. Empty
     * if nobody is consuming from it right now (for example right after the connection has
     * just been closed and the listener has not reconnected yet).
     */
    public Optional<String> findConsumerConnectionName(String queueName) {
        JsonNode queue = get("/api/queues/" + DEFAULT_VHOST + "/" + queueName);
        JsonNode consumerDetails = queue.path("consumer_details");
        if (!consumerDetails.isArray() || consumerDetails.isEmpty()) {
            return Optional.empty();
        }
        String connectionName = consumerDetails.get(0).path("channel_details").path("connection_name").asText();
        return connectionName.isBlank() ? Optional.empty() : Optional.of(connectionName);
    }

    /**
     * Force-closes the named AMQP connection, the management API's equivalent of pulling the
     * network cable on that client: the broker drops it immediately, and Spring AMQP's
     * listener container only resumes consuming once it reconnects, a few seconds later
     * depending on {@code spring.rabbitmq.listener.simple.recovery-interval}.
     */
    public void closeConnection(String connectionName) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/connections/" + encode(connectionName)))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Authorization", authorizationHeader)
                    .header("X-Reason", "integration-test-pause")
                    .DELETE()
                    .build();
            httpClient.send(request, BodyHandlers.discarding());
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("Could not close RabbitMQ connection " + connectionName, e);
        }
    }

    private JsonNode get(String path) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + path))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Authorization", authorizationHeader)
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, BodyHandlers.ofString());
            if (response.statusCode() == 404) {
                return objectMapper.nullNode();
            }
            return objectMapper.readTree(response.body());
        } catch (IOException | InterruptedException e) {
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
            throw new IllegalStateException("Management API call to " + baseUrl + path + " failed", e);
        }
    }

    private String encode(String value) {
        return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
