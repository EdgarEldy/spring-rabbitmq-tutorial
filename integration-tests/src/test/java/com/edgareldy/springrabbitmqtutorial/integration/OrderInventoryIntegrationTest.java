package com.edgareldy.springrabbitmqtutorial.integration;

import static org.assertj.core.api.Assertions.assertThat;

import com.edgareldy.springrabbitmqtutorial.integration.support.HttpApiClient;
import com.edgareldy.springrabbitmqtutorial.integration.support.HttpJsonResponse;
import com.edgareldy.springrabbitmqtutorial.integration.support.IntegrationRequests.CategoryRequest;
import com.edgareldy.springrabbitmqtutorial.integration.support.IntegrationRequests.CustomerRequest;
import com.edgareldy.springrabbitmqtutorial.integration.support.IntegrationRequests.LoginRequest;
import com.edgareldy.springrabbitmqtutorial.integration.support.IntegrationRequests.OrderRequest;
import com.edgareldy.springrabbitmqtutorial.integration.support.IntegrationRequests.ProductRequest;
import com.edgareldy.springrabbitmqtutorial.integration.support.IntegrationRequests.RegisterRequest;
import com.edgareldy.springrabbitmqtutorial.integration.support.QueueMessageStats;
import com.edgareldy.springrabbitmqtutorial.integration.support.RabbitManagementClient;
import java.io.File;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.function.ToLongFunction;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.testcontainers.containers.ComposeContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Black box, end to end test of the whole order-service / inventory-service / RabbitMQ
 * scenario described in the README's {@code feature/integration} section. Unlike every other
 * messaging test in this repository ({@code OrderEventProducerTest}, {@code
 * OrderEventConsumerTest}, {@code OrderEventDlqConsumerTest}), this one never boots either
 * service's Spring context in this JVM: it starts {@code docker-compose.it.yml} with
 * Testcontainers' {@link ComposeContainer} and talks to the two real packaged applications only
 * over HTTP, plus RabbitMQ's own management HTTP API for the assertions no HTTP endpoint can
 * answer, exactly as a genuine external caller (or RabbitMQ's management UI) would. This is the
 * "true black box" option the README names as preferred for this branch,
 * over booting both {@code @SpringBootApplication}s in one test JVM, which would be fragile
 * given the two services were never designed to share a single application context.
 * <p>
 * Two application-level listeners already exist purely to make the educational logs read
 * naturally ({@code EmailNotificationConsumer}/{@code SmsNotificationConsumer} in order-service,
 * {@code OrderEventDlqConsumer} in inventory-service): each one consumes and acknowledges its
 * queue immediately. A second, external consumer reading the same queue from this test would
 * race that application listener and usually lose. Scenarios 2 and 3 below sidestep that race
 * entirely by reading RabbitMQ's management HTTP API's cumulative {@code message_stats}
 * counters on the queue instead of trying to receive the message themselves: those counters
 * only ever increase, so they remain valid proof a message reached a queue long after the
 * application's own listener has already drained it.
 * <p>
 * Scenario 5 (priority) needs to pause {@code inventory-service}'s
 * {@code stockDecrementListener} from the outside to build up a backlog, something the
 * in-process messaging tests do directly through {@code RabbitListenerEndpointRegistry}, not
 * reachable here since that registry lives inside a separate process's JVM. This test's black
 * box equivalent is {@link RabbitManagementClient#closeConnection(String)}: forcing RabbitMQ to
 * drop the exact AMQP connection serving that listener's consumer. Spring AMQP's listener
 * container only resumes consuming once it reconnects, by default after
 * {@code spring.rabbitmq.listener.simple.recovery-interval} (5 seconds, left at its default in
 * {@code docker-compose.it.yml}), which is ample time to publish a handful of HTTP requests; the
 * scenario also re-checks for an early reconnection right before publishing the EXPRESS order and
 * closes the connection again if one is found, instead of relying solely on that 5-second margin.
 * The scenario is then designed so the assertion is a binary success/failure outcome rather
 * than a timing-sensitive read of interleaved stock values (see
 * {@code _05_ShouldProcessExpressOrderBeforeStandardBacklog}'s Javadoc for the exact reasoning),
 * which keeps it honest about the approximate nature of this pause instead of hiding a timing
 * assumption inside a fragile polling loop.
 * <p>
 * {@code docker-compose.it.yml} is a dedicated, self-contained compose file (own throwaway
 * postgres and rabbitmq, no fixed host ports, {@code app.order-cancellation-ttl-ms} shortened to
 * 8 seconds), not the root {@code docker-compose.yml}: that file reuses an already-running
 * shared postgres container on an external network, a convenience for local dev that a test (or
 * CI) cannot assume exists.
 * <p>
 * Requires Docker (or a Docker Desktop/remote Docker context Testcontainers can reach) and
 * builds both services' production Docker images from source on first run, which can take
 * several minutes; this is the slow, heavyweight end of this repository's test pyramid,
 * deliberately run through {@code mvn test} like every other Testcontainers test here rather
 * than a separate failsafe/{@code src/it/java} execution.
 * <p>
 * Created edgar.muhamyangabo on 12/24/26
 * Author : edgar.muhamyangabo
 * Date : 12/24/26
 * Project : spring-rabbitmq-tutorial
 */
@Testcontainers
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.MethodName.class)
class OrderInventoryIntegrationTest {

    private static final File COMPOSE_FILE = new File(System.getProperty("user.dir"), "../docker-compose.it.yml");

    private static final int ORDER_SERVICE_PORT = 8080;
    private static final int INVENTORY_SERVICE_PORT = 8081;
    private static final int RABBITMQ_MANAGEMENT_PORT = 15672;

    private static final String ORDER_EMAIL_NOTIFICATION_QUEUE = "order-email-notification-queue";
    private static final String ORDER_SMS_NOTIFICATION_QUEUE = "order-sms-notification-queue";
    private static final String ORDER_EVENTS_DLQ = "order-events-dlq";
    private static final String STOCK_DECREMENT_QUEUE = "stock-decrement-queue";

    @Container
    private static final ComposeContainer ENVIRONMENT = new ComposeContainer(COMPOSE_FILE)
            .withBuild(true)
            .withExposedService("order-service", ORDER_SERVICE_PORT,
                    Wait.forHttp("/actuator/health").forStatusCode(200).withStartupTimeout(Duration.ofMinutes(5)))
            .withExposedService("inventory-service", INVENTORY_SERVICE_PORT,
                    Wait.forHttp("/actuator/health").forStatusCode(200).withStartupTimeout(Duration.ofMinutes(5)))
            .withExposedService("rabbitmq", RABBITMQ_MANAGEMENT_PORT,
                    Wait.forHttp("/").forStatusCode(200).withStartupTimeout(Duration.ofMinutes(2)))
            .withStartupTimeout(Duration.ofMinutes(10));

    private HttpApiClient orderServiceClient;
    private HttpApiClient inventoryServiceClient;
    private RabbitManagementClient rabbitManagementClient;
    private String bearerToken;
    private Long customerId;
    // Set by _01 and reused by _03/_04, which do not care which product they order: only
    // _01, _02 and _05 need a product whose id lines up with one of inventory-service's three
    // seeded stock rows (product id 1, 2 and 3 respectively), so only those three scenarios
    // create a new product each.
    private long firstProductId;

    @BeforeAll
    void setUpOnce() {
        orderServiceClient = new HttpApiClient(
                "http://" + ENVIRONMENT.getServiceHost("order-service", ORDER_SERVICE_PORT)
                        + ":" + ENVIRONMENT.getServicePort("order-service", ORDER_SERVICE_PORT));
        inventoryServiceClient = new HttpApiClient(
                "http://" + ENVIRONMENT.getServiceHost("inventory-service", INVENTORY_SERVICE_PORT)
                        + ":" + ENVIRONMENT.getServicePort("inventory-service", INVENTORY_SERVICE_PORT));
        rabbitManagementClient = new RabbitManagementClient(
                "http://" + ENVIRONMENT.getServiceHost("rabbitmq", RABBITMQ_MANAGEMENT_PORT)
                        + ":" + ENVIRONMENT.getServicePort("rabbitmq", RABBITMQ_MANAGEMENT_PORT),
                "guest", "guest");

        bearerToken = registerAndLogin("integration-user", "integration-user@example.com", "password1234");
        customerId = createCustomer("Ada", "Lovelace", "+10000000000", "ada@example.com", "1 Analytical Engine Way");
    }

    @Test
    void _01_ShouldDecrementAuthoritativeStock_WhenOrderIsCreatedAndEventIsConsumed() {
        // inventory-service's V1__init_schema.sql seeds product id 1 with stock_quantity 100;
        // this product is the first one created in this test's fresh order_db, so it is also
        // assigned id 1 there, keeping the two services' independent id sequences aligned.
        firstProductId = createProduct("Integration Category 1", "Integration Product 1",
                new BigDecimal("10.00"), 1000);

        createOrder(customerId, firstProductId, 10, null);

        int stockQuantity = awaitStockQuantity(firstProductId, 90, Duration.ofSeconds(20));

        assertThat(stockQuantity).isEqualTo(90);
    }

    @Test
    void _02_ShouldDeadLetterEvent_WhenDecrementWouldExceedAuthoritativeStock() {
        // Mirrors the README's accepted staleness/drift trade-off: order-service only checks
        // its own cached Product.stockQuantity (seeded high here on purpose), so it happily
        // accepts an order inventory-service's authoritative stock (seeded at 50 for product
        // id 2) can never satisfy, which is exactly what should end up dead-lettered.
        long productId = createProduct("Integration Category 2", "Integration Product 2",
                new BigDecimal("5.00"), 1000);

        QueueMessageStats before = rabbitManagementClient.queueMessageStats(ORDER_EVENTS_DLQ);

        createOrder(customerId, productId, 200, null);

        // order-events-dlq receives this message purely through dead-lettering, never through
        // a client basic.publish, so its message_stats.publish counter never moves (verified
        // empirically against RabbitMQ 3.13, see QueueMessageStats' Javadoc); deliver_get does
        // increase once OrderEventDlqConsumer is handed the message.
        awaitQueueMetricIncrease(
                ORDER_EVENTS_DLQ, QueueMessageStats::deliverGetCount, before.deliverGetCount(),
                Duration.ofSeconds(20));

        int stockQuantity = getStockQuantity(productId);
        assertThat(stockQuantity).isEqualTo(50);
    }

    @Test
    void _03_ShouldBroadcastNotificationToBothFanoutQueues_WhenOrderIsCreated() {
        // Reuses _01's product: fanout delivery does not depend on which product is ordered,
        // and creating a third product here would shift the next id away from 3, which _05
        // needs to line up with inventory-service's third seeded stock row.
        QueueMessageStats emailBefore = rabbitManagementClient.queueMessageStats(ORDER_EMAIL_NOTIFICATION_QUEUE);
        QueueMessageStats smsBefore = rabbitManagementClient.queueMessageStats(ORDER_SMS_NOTIFICATION_QUEUE);

        createOrder(customerId, firstProductId, 1, null);

        // Unlike order-events-dlq, these two queues receive the notification through a real
        // client basic.publish (the fanout exchange), so message_stats.publish does increase.
        awaitQueueMetricIncrease(ORDER_EMAIL_NOTIFICATION_QUEUE, QueueMessageStats::publishCount,
                emailBefore.publishCount(), Duration.ofSeconds(15));
        awaitQueueMetricIncrease(ORDER_SMS_NOTIFICATION_QUEUE, QueueMessageStats::publishCount,
                smsBefore.publishCount(), Duration.ofSeconds(15));

        QueueMessageStats emailAfter = rabbitManagementClient.queueMessageStats(ORDER_EMAIL_NOTIFICATION_QUEUE);
        QueueMessageStats smsAfter = rabbitManagementClient.queueMessageStats(ORDER_SMS_NOTIFICATION_QUEUE);

        assertThat(emailAfter.publishCount()).isGreaterThan(emailBefore.publishCount());
        assertThat(smsAfter.publishCount()).isGreaterThan(smsBefore.publishCount());
    }

    /**
     * {@code docker-compose.it.yml} overrides {@code app.order-cancellation-ttl-ms} to 8 seconds
     * (versus the 15 minute production default in {@code OrderEventProducer}) specifically so
     * this scenario does not have to wait a quarter of an hour: the order's copy of the
     * {@code OrderCreatedEvent} sits on {@code order-cancellation-wait-queue} with that
     * per-message TTL and no consumer, then dead-letters into {@code order-cancellation-queue}
     * once it expires, where {@code OrderCancellationConsumer} flips the order to
     * {@code CANCELLED} since it is still {@code PENDING}.
     */
    @Test
    void _04_ShouldCancelOrder_WhenCancellationTtlExpiresWhileStillPending() {
        // Reuses _01's product for the same reason _03 does: the cancellation path does not
        // depend on which product is ordered, only on the order's own status over time.
        long orderId = createOrder(customerId, firstProductId, 1, null);

        String status = awaitOrderStatus(orderId, "CANCELLED", Duration.ofSeconds(20));

        assertThat(status).isEqualTo("CANCELLED");
    }

    /**
     * Builds a backlog on {@code stock-decrement-queue} while {@code inventory-service}'s
     * listener connection is closed from the outside (see this class's own Javadoc and
     * {@link RabbitManagementClient#closeConnection(String)}), then asserts the {@code EXPRESS}
     * order was delivered before every {@code STANDARD} one once the listener reconnects.
     * <p>
     * The assertion is deliberately a binary success/failure outcome rather than a sequence of
     * polled stock values, since polling cannot reliably tell which of several near-simultaneous
     * decrements happened first once the listener resumes draining the backlog. inventory-service
     * seeds product id 3 with an authoritative {@code stock_quantity} of 25. Three
     * {@code STANDARD} orders of quantity 1 are queued first, then one {@code EXPRESS} order of
     * quantity exactly 25:
     * <ul>
     *     <li>if the {@code EXPRESS} message is delivered first, as {@code x-max-priority}
     *     should guarantee once a backlog exists, stock is still 25 when it is processed, so the
     *     decrement succeeds exactly down to 0;</li>
     *     <li>if it were delivered after even one {@code STANDARD} message, at most 24 units
     *     would remain, so decrementing by 25 would go negative, throw
     *     {@code BusinessRuleException}, and dead-letter instead of applying, leaving the final
     *     stock strictly above 0.</li>
     * </ul>
     * A final stock of exactly 0 is therefore only possible if the {@code EXPRESS} order was
     * processed first, which is the one outcome this test accepts.
     */
    @Test
    void _05_ShouldProcessExpressOrderBeforeStandardBacklog_WhenListenerConnectionIsPaused() {
        // The third product ever created in this test class (after _01 and _02), so it is
        // assigned id 3 in order-service's own fresh order_db, lining up with
        // inventory-service's third seeded stock row (stock_quantity 25); _03 and _04
        // deliberately reuse _01's product instead of creating their own precisely to keep
        // this alignment intact.
        long productId = createProduct("Integration Category 3", "Integration Product 3",
                new BigDecimal("2.00"), 1000);

        pauseStockDecrementListener();
        for (int i = 0; i < 3; i++) {
            createOrder(customerId, productId, 1, "STANDARD");
        }
        // Re-close the connection right before the EXPRESS order in case the default
        // recovery-interval (5s) already let the listener reconnect while the three STANDARD
        // orders were being created, which would otherwise let it start draining the backlog
        // before the EXPRESS event is even published. No explicit resume is needed either way:
        // the listener container reconnects on its own once recovery-interval elapses.
        pauseStockDecrementListenerIfReconnected();
        createOrder(customerId, productId, 25, "EXPRESS");

        int stockQuantity = awaitStockQuantity(productId, 0, Duration.ofSeconds(30));

        assertThat(stockQuantity).isEqualTo(0);
    }

    private void pauseStockDecrementListener() {
        Optional<String> connectionName = rabbitManagementClient.findConsumerConnectionName(STOCK_DECREMENT_QUEUE);
        if (connectionName.isEmpty()) {
            throw new IllegalStateException(
                    "No consumer currently found on " + STOCK_DECREMENT_QUEUE + "; cannot pause it");
        }
        rabbitManagementClient.closeConnection(connectionName.get());
    }

    private void pauseStockDecrementListenerIfReconnected() {
        rabbitManagementClient.findConsumerConnectionName(STOCK_DECREMENT_QUEUE)
                .ifPresent(rabbitManagementClient::closeConnection);
    }

    private String registerAndLogin(String username, String email, String password) {
        orderServiceClient.post("/api/v1/auth/register", new RegisterRequest(username, email, password), null);
        HttpJsonResponse login = orderServiceClient.post(
                "/api/v1/auth/login", new LoginRequest(username, password), null);
        assertThat(login.statusCode()).isEqualTo(200);
        return login.body().data().path("token").asText();
    }

    private Long createCustomer(String firstName, String lastName, String telephone, String email, String address) {
        HttpJsonResponse response = orderServiceClient.post(
                "/api/v1/customers",
                new CustomerRequest(firstName, lastName, telephone, email, address),
                bearerToken);
        assertThat(response.statusCode()).isEqualTo(201);
        return response.body().data().path("id").asLong();
    }

    private long createProduct(String categoryName, String productName, BigDecimal unitPrice, int stockQuantity) {
        HttpJsonResponse category = orderServiceClient.post(
                "/api/v1/categories", new CategoryRequest(categoryName), bearerToken);
        assertThat(category.statusCode()).isEqualTo(201);
        long categoryId = category.body().data().path("id").asLong();

        HttpJsonResponse product = orderServiceClient.post(
                "/api/v1/products",
                new ProductRequest(categoryId, productName, unitPrice, stockQuantity),
                bearerToken);
        assertThat(product.statusCode()).isEqualTo(201);
        return product.body().data().path("id").asLong();
    }

    private long createOrder(Long customerId, long productId, int quantity, String priority) {
        HttpJsonResponse response = orderServiceClient.post(
                "/api/v1/orders", new OrderRequest(customerId, productId, quantity, priority), bearerToken);
        assertThat(response.statusCode()).isEqualTo(201);
        return response.body().data().path("id").asLong();
    }

    private int getStockQuantity(long productId) {
        HttpJsonResponse response = inventoryServiceClient.get("/api/v1/stock/" + productId, bearerToken);
        assertThat(response.statusCode()).isEqualTo(200);
        return response.body().data().path("stockQuantity").asInt();
    }

    private int awaitStockQuantity(long productId, int expectedQuantity, Duration timeout) {
        Instant deadline = Instant.now().plus(timeout);
        int lastSeen = -1;
        while (Instant.now().isBefore(deadline)) {
            lastSeen = getStockQuantity(productId);
            if (lastSeen == expectedQuantity) {
                return lastSeen;
            }
            sleep(Duration.ofMillis(300));
        }
        throw new AssertionError("Stock for product " + productId + " never reached " + expectedQuantity
                + ", last observed value was " + lastSeen);
    }

    private String awaitOrderStatus(long orderId, String expectedStatus, Duration timeout) {
        Instant deadline = Instant.now().plus(timeout);
        String lastSeen = null;
        while (Instant.now().isBefore(deadline)) {
            HttpJsonResponse response = orderServiceClient.get("/api/v1/orders/" + orderId, bearerToken);
            lastSeen = response.body().data().path("status").asText();
            if (expectedStatus.equals(lastSeen)) {
                return lastSeen;
            }
            sleep(Duration.ofMillis(500));
        }
        throw new AssertionError("Order " + orderId + " never reached status " + expectedStatus
                + ", last observed status was " + lastSeen);
    }

    private void awaitQueueMetricIncrease(
            String queueName,
            ToLongFunction<QueueMessageStats> metric,
            long baselineValue,
            Duration timeout) {
        Instant deadline = Instant.now().plus(timeout);
        long lastSeen = baselineValue;
        while (Instant.now().isBefore(deadline)) {
            lastSeen = metric.applyAsLong(rabbitManagementClient.queueMessageStats(queueName));
            if (lastSeen > baselineValue) {
                return;
            }
            sleep(Duration.ofMillis(300));
        }
        throw new AssertionError("Queue " + queueName + "'s metric never increased past "
                + baselineValue + ", last observed value was " + lastSeen);
    }

    private void sleep(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while polling", e);
        }
    }
}
