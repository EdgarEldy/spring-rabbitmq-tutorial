# spring-rabbitmq-tutorial

A focused, hands-on walkthrough of integrating **RabbitMQ** as the communication bus between two independent **Spring Boot 3.5.x** (Spring Framework 6, Java 17) microservices: a producer and a consumer, each with its own database, plus a small shared JWT authentication between them.

This is a **monorepo**: one Git repository, two service folders (`order-service`, `inventory-service`), each with its own `pom.xml` and its own deployment lifecycle. Deliberately kept to two services (no service registry, no config server, no API gateway), so the whole example stays about RabbitMQ as an inter-service bus, not about the wider Spring Cloud stack (that is `spring-microservices-tutorial`'s job).

This document is the **complete specification** of the project: it is meant to be followed step by step to implement each branch.

## Table of contents

- [Service decomposition](#service-decomposition)
- [Business scenario](#business-scenario)
- [RabbitMQ fundamentals](#rabbitmq-fundamentals)
- [Why only two services, and what is deliberately left out](#why-only-two-services-and-what-is-deliberately-left-out)
- [Authentication](#authentication)
- [Tech stack](#tech-stack)
- [Architecture overview](#architecture-overview)
- [Data model](#data-model)
- [Branching strategy](#branching-strategy)
- [Repository structure](#repository-structure)
- [Standard response format](#standard-response-format)
- [Testing strategy](#testing-strategy)
  - [Test naming convention](#test-naming-convention)
- [feature/core-architecture](#featurecore-architecture)
- [feature/order-service](#featureorder-service)
- [feature/inventory-service](#featureinventory-service)
- [feature/integration](#featureintegration)
- [Bonus: RPC over AMQP (optional)](#bonus-rpc-over-amqp-optional)
- [Order of work](#order-of-work)
- [Code conventions](#code-conventions)
- [Concepts covered](#concepts-covered)
- [How to follow this tutorial](#how-to-follow-this-tutorial)

## Service decomposition

| Service | Owns | Role |
|---|---|---|
| `order-service` | `categories`, `products` (with a cached `stock_quantity`), `customers`, `orders`, `users` | REST API, JWT issuer, **RabbitMQ producer** |
| `inventory-service` | `stock` (authoritative stock per product) | **RabbitMQ consumer**, exposes one read-only, JWT-protected endpoint |

Two databases, one per service (`order_db` and `inventory_db`), no cross-service foreign key. `inventory-service` never queries `order-service`'s database, and `order-service` never queries `inventory-service`'s: the only thing that crosses the boundary is the `OrderCreatedEvent` message and, for reads, a JWT issued by `order-service` and trusted by `inventory-service`.

## Business scenario

A client registers and logs in through `order-service`, then places an order. `order-service` persists the order and, once its transaction commits, **publishes an `OrderCreatedEvent`** to RabbitMQ. `inventory-service`, running as a completely separate process (and, in `docker-compose.yml`, a separate container), **consumes that event asynchronously and decrements the authoritative stock** for the ordered product. Neither service calls the other synchronously over HTTP anywhere in this tutorial: RabbitMQ is the only channel between them, which is precisely what makes this a clean illustration of event-driven, inter-service messaging rather than a monolith with a message broker bolted on.

## RabbitMQ fundamentals

This tutorial deliberately stretches the order/inventory scenario to touch every core RabbitMQ concept, rather than introducing a new domain for each one. The underlying business story stays the same; what changes is how many different AMQP mechanisms get exercised against it.

### Exchange types at a glance

| Exchange type | Routing logic | Used in this tutorial for |
|---|---|---|
| **Topic** | Routes to every queue whose binding pattern matches the message's routing key (`*` = exactly one word, `#` = zero or more) | `order-events-exchange`: `order.created` routes to `inventory-service`'s stock decrement, with room to add `order.cancelled`, `order.refunded`, etc. later without touching the exchange |
| **Fanout** | Ignores the routing key entirely; delivers a copy of the message to **every** bound queue | `order-notifications-exchange`: broadcasts the same "order placed" notification to an email queue and an SMS queue independently |
| **Direct** | Exact routing-key match only, no wildcards | Not declared as a separate exchange here, but every topic binding in this tutorial that uses a literal key (no `*`/`#`) behaves like a direct binding, called out so the distinction is explicit rather than assumed |
| **Headers** | Matches on message header values instead of the routing key | Not used, mentioned here only so the four built-in exchange types are named and contrasted, not left as a gap |

- **Exchanges and exchange types**: `order-events-exchange` is declared as a **topic exchange** in `order-service`. A topic exchange routes a message to every queue whose binding pattern matches the message's **routing key** (`order.created` here matches a binding of `order.*` or `order.#`), leaving room to add other routing keys later without touching the exchange itself.
- **Fanout exchange for broadcast notifications**: `order-service` also declares `order-notifications-exchange` as a **fanout exchange**. When an order is placed, the same notification message is published once but delivered to every queue bound to it: `order-email-notification-queue` and `order-sms-notification-queue`, each consumed by its own small listener (`EmailNotificationConsumer`, `SmsNotificationConsumer`) that just logs what it would send. This is the canonical "broadcast to N independent subscribers" use case fanout exists for, kept inside `order-service` so the tutorial doesn't need a third microservice to demonstrate it.
- **Queues and bindings live with the consumer, not the producer**: `inventory-service` declares `stock-decrement-queue`, bound to `order-events-exchange` with the routing key `order.created`. This reflects a real multi-service topology: the producer only needs to know the exchange's name; it is each consumer's own responsibility to declare the queue and binding it needs.
- **Publisher confirms and returns**: `order-service`'s `RabbitTemplate` is configured with **publisher confirms** (the broker acknowledges that a published message was accepted and routed to at least one queue) and **mandatory + returns** (the broker calls back if a message matched no binding at all, instead of silently dropping it).
- **Consumer acknowledgements and prefetch**: `inventory-service` uses **manual acknowledgement** (`AcknowledgeMode.MANUAL`), the message stays unacked, and therefore redeliverable, until the stock decrement succeeds, with an explicit, low `prefetch-count`.
- **Delivery semantics**: **at-least-once** delivery. `StockService.decrementStock` must tolerate being called more than once for the same event; this tutorial calls out the idempotency gap rather than fully solving it (see [feature/inventory-service](#featureinventory-service)).
- **Error handling: retry and dead-letter exchange (DLX)**: a message that keeps failing is retried a bounded number of times with backoff, then nacked without requeue, which RabbitMQ routes to `order-events-dlx` → `order-events-dlq`, a separate queue in the same `inventory-service`, so a chain of bad messages never blocks the main queue.
- **Quorum queue**: RabbitMQ's modern recommendation for any queue whose messages must survive a node failure is the quorum queue (Raft-replicated). `stock-decrement-queue` does not use one, for a concrete reason named below; this tutorial still names the feature here rather than skipping it, since no other queue in this tutorial is a realistic candidate either (every other queue is either non-critical, like the notification queues, or structurally incompatible with quorum mode, like the TTL wait queue).
- **Priority queue**: `stock-decrement-queue` declares the `x-max-priority` argument (10 levels), which requires it to be a **classic queue**, not a quorum queue: RabbitMQ rejects `x-max-priority` on a quorum queue outright at declare time (`PRECONDITION_FAILED`), since quorum queues have no message-priority feature at all. `Order.priority` (`STANDARD` or `EXPRESS`) is mapped to the AMQP message's `priority` property when `OrderEventProducer` publishes: an `EXPRESS` order's event is set to a high priority so RabbitMQ prefers delivering it before queued `STANDARD` events once the queue has a backlog. A priority queue only changes delivery *order* under backlog; it does not bypass prefetch or acknowledgement.
- **Message TTL + DLX used for scheduling, not just for errors**: the same dead-letter mechanism from error handling has a second, unrelated use: delaying work. Alongside the stock decrement, `order-service` publishes a copy of the order to `order-cancellation-wait-queue`, a queue with **no consumer** and a per-message **TTL** (e.g. 15 minutes) and its own `x-dead-letter-exchange`. Nothing ever reads that queue directly; messages simply sit there until their TTL expires, at which point RabbitMQ dead-letters them into `order-cancellation-queue`, consumed by `OrderCancellationConsumer`, which auto-cancels the order if it is still `PENDING`. This is the classic "TTL + DLX as a poor-man's delayed message / scheduler" pattern, worth naming explicitly as a second reason DLX topology shows up in a RabbitMQ codebase, distinct from the retry/error-handling DLX above.
- **Request/reply over AMQP (RPC)**: covered separately, and deliberately kept out of the main event-driven flow; see [Bonus: RPC over AMQP (optional)](#bonus-rpc-over-amqp-optional) for why and how.

## Why only two services, and what is deliberately left out

Keeping this tutorial to a producer and a consumer is itself a deliberate scope decision, not a simplification taken for lack of time:

- **No service registry, no config server, no API gateway.** With exactly two services and a fixed `docker-compose.yml` network, hardcoded hostnames (`order-service`, `inventory-service`) are honest and simple; introducing Eureka/Spring Cloud Config/Gateway here would teach infrastructure machinery disconnected from the thing this tutorial is actually about: RabbitMQ. `spring-microservices-tutorial` is where that stack belongs.
- **No synchronous inter-service call (no OpenFeign, no `RestClient`).** `order-service` keeps its own cached `stock_quantity` on `Product` for the pre-order check (*"is there enough stock to accept this order"*), while `inventory-service` holds the authoritative count that is actually decremented. The two numbers can drift; this is called out explicitly in [feature/inventory-service](#featureinventory-service) as the accepted trade-off of staying event-driven-only, rather than quietly papered over. [Bonus: RPC over AMQP (optional)](#bonus-rpc-over-amqp-optional) shows what a synchronous-style alternative would look like, over AMQP rather than HTTP, precisely to make this trade-off concrete rather than contradicting it.
- **No Saga, no choreography.** With only one event and one consumer, there is no multi-step business transaction to coordinate: a full choreographed Saga (as in `spring-microservices-tutorial`) needs at least two services talking back and forth, which is exactly what this tutorial avoids by design.

## Authentication

A small, hand-rolled JWT setup, not a dedicated `auth-service` nor Spring Cloud Gateway security, just enough to show that **a token issued by one service can be trusted by another** without either calling back to an identity provider:

- `order-service` owns the only `users` table and the only `/api/v1/auth/**` endpoints (`register`, `login`). On login, it signs a JWT with a secret read from `JWT_SECRET` (shared across both services via `.env`, never hardcoded).
- `order-service` requires a valid bearer JWT on every write endpoint (`POST`/`PUT`/`DELETE` on categories, products, customers, orders); `GET` endpoints stay public, matching the simple public-catalog/protected-write split used across the rest of this tutorial series.
- `inventory-service` has **no login endpoint of its own** and no `users` table. It only **validates** the JWT it receives (same secret, same claims), on its one endpoint: `GET /api/v1/stock/{productId}`. This is the entire point of the exercise: proving the token is portable across a service boundary without a shared session store or a call back to `order-service`.
- No roles, no permissions, no refresh tokens, no token blacklist here: that whole RBAC/token-lifecycle depth already exists in `spring-security-tutorial` and would be out of proportion for a two-service messaging tutorial. A single authenticated-or-not check is enough to demonstrate the pattern.

## Tech stack

| Component | Choice |
|---|---|
| Framework | Spring Boot 3.5.x (Spring Framework 6) |
| Language | Java 17 (LTS) |
| Build | Maven (reactor aggregator at the repo root for convenience; each service still has its own independent `pom.xml` and lifecycle) |
| Message broker | RabbitMQ 3.13 (with the management plugin) |
| AMQP client | Spring AMQP (`spring-boot-starter-amqp`) |
| Database | PostgreSQL 16, **one database per service** (`order_db`, `inventory_db`), single container, two databases |
| ORM | Spring Data JPA / Hibernate |
| Migrations | Flyway, one migration history per service |
| Authentication | `bcrypt` (Spring Security Crypto) + `jjwt`, hand-rolled, shared secret between the two services |
| DTO mapping | MapStruct + Lombok |
| API documentation | springdoc-openapi per service |
| Monitoring | Spring Boot Actuator on both services |
| Tests | JUnit 5, Mockito, Testcontainers (PostgreSQL + RabbitMQ) |
| CI/CD | GitHub Actions, one job per service |
| Containerization | Docker, docker-compose (both services + PostgreSQL + RabbitMQ) |

## Architecture overview

```
                 register/login (JWT issued)
      client ───────────────────────────────▶  order-service ───▶ order_db
                                                     │  (PENDING stock check
                                                     │   against its own cached
                                                     │   Product.stockQuantity)
                                                     │
                                                     ├─▶ order-events-exchange (topic)
                                                     │     routing key "order.created", message
                                                     │     priority set from Order.priority
                                                     │          │
                                                     │          ▼
                                                     │     stock-decrement-queue (classic,
                                                     │     priority-aware) ──▶ inventory-service
                                                     │
                                                     ├─▶ order-notifications-exchange (fanout)
                                                     │          ├─▶ order-email-notification-queue
                                                     │          └─▶ order-sms-notification-queue
                                                     │              (both consumed inside order-service)
                                                     │
                                                     └─▶ order-cancellation-wait-queue
                                                            (per-message TTL, no consumer)
                                                                │ on expiry, dead-letters
                                                                ▼
                                                           order-cancellation-queue
                                                                │ auto-cancels the order
                                                                ▼ if still PENDING
                                              ┌─────────────┐
                                              │  RabbitMQ   │
                                              └─────┬───────┘
                                                     ▼
      client ──── GET /stock/{id} (same JWT) ──▶ inventory-service ───▶ inventory_db
                                              (decrements authoritative stock
                                               on message consumption)
```

- `order-service` is the only service a client ever registers/logs into.
- The JWT it issues is also accepted by `inventory-service`, for its one read endpoint: no second login, no call back to `order-service` to validate the token.
- The only link between the two services' runtime behavior is the RabbitMQ message; there is no HTTP call in either direction.
- The fanout notification queues and the TTL cancellation queue both live and are consumed inside `order-service` itself: they exercise extra RabbitMQ topology without requiring a third microservice.

## Data model

Two separate databases, no cross-service foreign key.

```
order_db:        categories (id, category_name)
                      │ 1
                      │
                      │ N
                  products (id, category_id, product_name, unit_price, stock_quantity)
                      │ 1
                      │
                      │ N
                  orders (id, customer_id, product_id, quantity, total, status, priority)
                      │ N
                      │
                      │ 1
                  customers (id, first_name, last_name, telephone, email, address)

                  users (id, username, email, password_digest)
                  (no relation to customers: a user is "who can call the API",
                   a customer is "who an order is billed to", kept separate
                   on purpose, same reasoning as auth/customer separation in
                   spring-microservices-tutorial, just without a second service)

inventory_db:     stock (id, product_id, stock_quantity)
                  └─ product_id: plain value referencing order-service's
                     products.id, no FK, never resolved via a live call,
                     seeded to match order_db's initial product data
```

### Column details

**products** (`order_db`)
| Column | Type | Constraints |
|---|---|---|
| id | BIGINT | PK, auto-increment |
| category_id | BIGINT | FK → categories.id, NOT NULL |
| product_name | VARCHAR(255) | NOT NULL |
| unit_price | NUMERIC(12,2) | NOT NULL, > 0 |
| stock_quantity | INT | NOT NULL, ≥ 0: a **cached** copy, used only for the pre-order check; `inventory-service`'s `stock` table is the authoritative one |

**orders** (`order_db`)
| Column | Type | Constraints |
|---|---|---|
| id | BIGINT | PK, auto-increment |
| customer_id | BIGINT | FK → customers.id, NOT NULL |
| product_id | BIGINT | FK → products.id, NOT NULL |
| quantity | INT | NOT NULL, > 0 |
| total | NUMERIC(12,2) | NOT NULL, computed = quantity × unit_price |
| status | VARCHAR(20) | NOT NULL, default `PENDING`. Can also become `CANCELLED` (auto-cancelled by `OrderCancellationConsumer` after the TTL+DLX delay if still `PENDING`). This tutorial does not flip it to `CONFIRMED` (no feedback channel from `inventory-service`, unlike `spring-microservices-tutorial`'s Saga); it exists only to show that the order was accepted and an event was published |
| priority | VARCHAR(20) | NOT NULL, default `STANDARD`, or `EXPRESS`. Mapped to the AMQP message priority of the published `OrderCreatedEvent` |

**users** (`order_db`)
| Column | Type | Constraints |
|---|---|---|
| id | BIGINT | PK, auto-increment |
| username | VARCHAR(255) | NOT NULL, UNIQUE |
| email | VARCHAR(255) | NOT NULL, UNIQUE |
| password_digest | VARCHAR(255) | NOT NULL, BCrypt hash |

**stock** (`inventory_db`)
| Column | Type | Constraints |
|---|---|---|
| id | BIGINT | PK, auto-increment |
| product_id | BIGINT | NOT NULL, UNIQUE: plain value, no FK |
| stock_quantity | INT | NOT NULL, ≥ 0: the authoritative count, decremented by `OrderEventConsumer` |

## Branching strategy

| Branch | Role |
|---|---|
| `master` | Stable, production-ready code. No direct commits; receives exactly one Pull Request, from `develop`. |
| `develop` | Integration branch. Every `feature/**` branch is created from it and merged back into it via its own Pull Request. |
| `feature/core-architecture` | Technical foundation shared by both services, merged first: `common-lib` (`ApiResponse<T>`/`PageResponse<T>`/base exceptions/`OrderCreatedEvent`/`JwtService`), per-service `OpenApiConfig`/Actuator/`GlobalExceptionHandler`, Flyway `V1` schemas for both databases, Docker, docker-compose, CI. |
| `feature/order-service` | Categories/products/customers/orders CRUD, auth (register/login), RabbitMQ producer (topic + fanout exchanges, TTL/DLX cancellation). |
| `feature/inventory-service` | RabbitMQ consumer, priority queue, stock decrement, dead-letter handling, the one JWT-protected read endpoint. |
| `feature/integration` | End-to-end test across both services and the real broker. |
| `feature/rpc-bonus` | Optional. Adds an AMQP request/reply (RPC) endpoint, kept off the main order flow; see [Bonus: RPC over AMQP (optional)](#bonus-rpc-over-amqp-optional). |

## Repository structure

```
spring-rabbitmq-tutorial/
├── common-lib/
│   ├── pom.xml
│   └── src/main/java/com/edgareldy/springrabbitmqtutorial/common/
│       ├── dto/
│       │   ├── ApiResponse.java
│       │   └── PageResponse.java
│       ├── exception/
│       │   ├── ResourceNotFoundException.java
│       │   ├── BusinessRuleException.java
│       │   └── BaseExceptionHandler.java
│       ├── event/
│       │   └── OrderCreatedEvent.java        (shared message payload, the only cross-service contract)
│       └── security/
│           └── JwtService.java               (encode/decode, shared secret, used by both services)
├── order-service/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/edgareldy/springrabbitmqtutorial/orderservice/
│       │   │   ├── OrderServiceApplication.java
│       │   │   ├── config/
│       │   │   │   ├── OpenApiConfig.java
│       │   │   │   ├── SecurityConfig.java
│       │   │   │   └── RabbitMQConfig.java    (order-events-exchange + order-notifications-exchange
│       │   │   │                                + order-cancellation-wait-queue/DLX topology;
│       │   │   │                                the stock-decrement-queue binding itself is the
│       │   │   │                                consumer's job, not declared here)
│       │   │   ├── entity/ (Category, Product, Customer, Order, User)
│       │   │   ├── repository/
│       │   │   ├── dto/ (category/, product/, customer/, order/, auth/)
│       │   │   ├── mapper/
│       │   │   ├── security/ (JwtAuthFilter, UserDetailsServiceImpl)
│       │   │   ├── service/ (+ impl/)
│       │   │   ├── controller/ (+ AuthController)
│       │   │   └── messaging/
│       │   │       ├── producer/OrderEventProducer.java
│       │   │       └── consumer/ (EmailNotificationConsumer, SmsNotificationConsumer,
│       │   │                       OrderCancellationConsumer)
│       │   └── resources/
│       │       ├── application.yml / -dev.yml / -test.yml / -prod.yml
│       │       └── db/migration/V1__init_schema.sql
│       └── test/java/com/edgareldy/springrabbitmqtutorial/orderservice/
│           ├── controller/ (MockMvc)
│           ├── service/ (Mockito)
│           ├── security/ (JwtServiceTest, auth flow)
│           └── messaging/ (producer tests, fanout notification tests, TTL/cancellation
│                            tests, all against Testcontainers RabbitMQ)
├── inventory-service/
│   ├── Dockerfile
│   ├── pom.xml
│   └── src/
│       ├── main/
│       │   ├── java/com/edgareldy/springrabbitmqtutorial/inventoryservice/
│       │   │   ├── InventoryServiceApplication.java
│       │   │   ├── config/
│       │   │   │   ├── OpenApiConfig.java
│       │   │   │   ├── SecurityConfig.java    (validates the JWT, no login endpoint)
│       │   │   │   ├── RabbitMQConfig.java    (stock-decrement-queue: classic queue + x-max-priority,
│       │   │   │                                binding, DLX topology, listener container factory;
│       │   │   │                                feature/rpc-bonus adds the RPC request queue here)
│       │   │   ├── entity/Stock.java
│       │   │   ├── repository/StockRepository.java
│       │   │   ├── dto/stock/StockResponse.java
│       │   │   ├── mapper/StockMapper.java
│       │   │   ├── security/JwtAuthFilter.java   (validation only, duplicated wiring, same JwtService from common-lib)
│       │   │   ├── service/ (StockService + impl/)
│       │   │   ├── controller/StockController.java
│       │   │   └── messaging/consumer/ (OrderEventConsumer, OrderEventDlqConsumer,
│       │   │                             StockCheckRpcConsumer - feature/rpc-bonus only)
│       │   └── resources/
│       │       ├── application.yml / -dev.yml / -test.yml / -prod.yml
│       │       └── db/migration/V1__init_schema.sql
│       └── test/java/com/edgareldy/springrabbitmqtutorial/inventoryservice/
│           ├── controller/
│           ├── service/
│           └── messaging/ (consumer tests, manual ack, priority ordering, DLQ,
│                            Testcontainers RabbitMQ)
├── integration-tests/
│   ├── pom.xml   (no main sources, test-only module)
│   └── src/test/java/com/edgareldy/springrabbitmqtutorial/integration/
│       ├── OrderInventoryIntegrationTest.java   (the 5 feature/integration scenarios)
│       └── support/ (HttpApiClient, RabbitManagementClient, IntegrationRequests)
├── docker-compose.yml      (order-service + inventory-service + PostgreSQL + RabbitMQ)
├── docker-compose.it.yml   (dedicated, self-contained stack for OrderInventoryIntegrationTest)
├── .github/workflows/ci.yml
├── pom.xml   (reactor aggregator: common-lib, order-service, inventory-service, integration-tests)
└── README.md
```

## Standard response format

Same principle as the rest of the series: every HTTP response, on both services, is wrapped in `ApiResponse<T>` (now living in `common-lib`, so both services depend on the exact same class rather than two copies that could drift), with `PageResponse<T>` for paginated lists. See `spring-boot-tutorial`'s README for the full contract.

## Testing strategy

| Layer | Tool | What it verifies | Lives in |
|---|---|---|---|
| Repository | `@DataJpaTest` + Testcontainers (real PostgreSQL) | Queries and constraints against each service's own schema | each service's `repository/` test package |
| Service | JUnit 5 + Mockito | Business rules, with repository/producer dependencies mocked | each service's `service/` test package |
| Controller | `@WebMvcTest` | HTTP status codes, payload shape, JWT-protected vs public routes | each service's `controller/` test package |
| Messaging | Testcontainers RabbitMQ | `order-service`: publish + confirms/returns, fanout delivery to both notification queues, TTL+DLX cancellation. `inventory-service`: consumption, manual ack, priority ordering under backlog, DLQ routing | each service's `messaging/` test package |
| Integration | Testcontainers `ComposeContainer` driving `docker-compose.it.yml` (both services' real Docker images, their own throwaway postgres and rabbitmq), over HTTP and RabbitMQ's management HTTP API | The full flow: register → login → create order → event consumed → stock decremented, plus the DLQ, fanout, TTL+DLX cancellation and priority scenarios | `integration-tests` module, `feature/integration` |

### Test naming convention

Every test method, at every layer and in both services, is named `_NN_Should<Outcome>_When<Condition>`, exactly as in the rest of this tutorial series:

```java
@Test
void _01_ShouldPublishOrderCreatedEvent_WhenOrderIsCreated() { ... }

@Test
void _02_ShouldReturn401_WhenNoJwtIsProvided() { ... }
```

## feature/core-architecture

Technical foundation shared by both services, merged first into `develop`, before any CRUD or
messaging logic exists. Combines what would otherwise be a separate `feature/common-lib`
branch with the per-service technical skeleton and the containerization/CI setup, the same
scope `spring-boot-tutorial`'s own `feature/core-architecture` covers for its single service.

### Tasks

- [x] `common-lib`: `ApiResponse<T>`, `PageResponse<T>`
- [x] `common-lib`: `ResourceNotFoundException`, `BusinessRuleException`, `BaseExceptionHandler` each service's own `@RestControllerAdvice` extends
- [x] `common-lib`: `OrderCreatedEvent` (`orderId`, `productId`, `quantity`, `priority`): the one message contract both services compile against, so a breaking change fails the whole monorepo build immediately, not silently in production
- [x] `common-lib`: `JwtService`: `generateToken(username)`, `validateToken(token)`, `extractUsername(token)`. HMAC-signed with a secret read from `JWT_SECRET`, used identically by `order-service` (issuing) and `inventory-service` (validating only)
- [x] Per service (`order-service` and `inventory-service`): `OpenApiConfig` (title, description, version), Actuator exposing `health`/`info`/`metrics`, `application.yml` plus `-dev`/`-test`/`-prod` profiles
- [x] Per service: `GlobalExceptionHandler` (`@RestControllerAdvice` extending `common-lib`'s `BaseExceptionHandler`), wired early even though the only exceptions it can see yet are `ResourceNotFoundException`/`BusinessRuleException`/validation errors
- [x] Flyway `V1__init_schema.sql` for `order_db` (`categories`, `products`, `customers`, `orders`, `users` tables with FKs) and a separate `V1__init_schema.sql` for `inventory_db` (`stock` table), created before any JPA entity exists for them
- [x] `Dockerfile` per service (multi-stage: Maven build, then a JRE-only runtime image)
- [x] `docker-compose.yml`: `order-service` + `inventory-service` + RabbitMQ (with the management plugin) + the two databases created inside the host's already-running shared PostgreSQL container, reading `.env`
- [x] `.env.example`: `JWT_SECRET`, `DB_*` for both services, `RABBITMQ_*`
- [x] `.github/workflows/ci.yml`: builds and tests the Maven reactor on every push/PR

### Configuration notes

- **No separate `feature/common-lib` branch.** With only two services, giving the shared JAR
  its own full branch lifecycle (its own PR, its own review pass) would add ceremony without
  adding clarity; its handful of classes are simple enough to build alongside the rest of the
  technical skeleton in one pass. `common-lib` still exists as its own Maven module and is
  still the only thing both services' main code depends on in common (see
  [Code conventions](#code-conventions)) ; only the branch boundary disappears.
- **Database schemas exist before the entities that use them.** Both `V1__init_schema.sql`
  migrations are written against the full [Data model](#data-model) up front, exactly as
  `spring-boot-tutorial` does on its own `feature/core-architecture`. `feature/order-service`
  and `feature/inventory-service` then add JPA entities, repositories and business logic on
  top of tables that already exist, rather than growing the schema branch by branch.
- **Docker and CI come first, not last.** `docker-compose up` already boots both services
  (with nothing behind their endpoints yet) from this branch onward, instead of only working
  once `feature/integration` finishes. `feature/integration` therefore no longer builds this
  infrastructure, only the end-to-end scenarios that exercise it.
- **`docker-compose.yml` reuses an already-running shared PostgreSQL container** instead of
  declaring its own, joining its Docker network and creating `order_db`/`inventory_db` inside
  it on first run (`db-init`, a one-shot service). RabbitMQ, by contrast, still gets its own
  container here, since nothing else in this tutorial's environment already provides one.

## feature/order-service

### Endpoints

| Method | URL | Description | Access |
|---|---|---|---|
| POST | `/api/v1/auth/register` | Sign up | Public |
| POST | `/api/v1/auth/login` | Sign in, returns a JWT | Public |
| GET | `/api/v1/categories`, `/api/v1/products`, `/api/v1/customers`, `/api/v1/orders` (+ `/{id}`) | Read catalog/orders | Public |
| POST/PUT/DELETE | same resources | Write | Authenticated (any valid JWT) |

### Tasks

- [x] `Category`, `Product` (with `stockQuantity`), `Customer`, `Order` (with `status`, `priority`), `User` entities + repositories
- [x] DTOs, MapStruct mappers
- [x] `AuthController`/`AuthService`: register (BCrypt hash), login (issues JWT via `common-lib`'s `JwtService`)
- [x] `JwtAuthFilter` (`OncePerRequestFilter`): extracts and validates the bearer token, sets the security context; `SecurityConfig` permits `GET` and `/api/v1/auth/**`, requires authentication on every write
- [x] `CategoryService`/`ProductService`/`CustomerService`/`OrderService` (+ impl), REST controllers
- [x] `OrderServiceImpl.create`: checks `product.stockQuantity >= quantity` (`BusinessRuleException` otherwise, using the **cached** value only), computes `total`, persists the order with its `priority`
- [x] `RabbitMQConfig`: declares `order-events-exchange` (`TopicExchange`, no queue/binding, that topology belongs to the consumer), `order-notifications-exchange` (`FanoutExchange`) with its two bound queues (`order-email-notification-queue`, `order-sms-notification-queue`), and the `order-cancellation-wait-queue`/`order-cancellation-exchange`/`order-cancellation-queue` TTL+DLX topology
- [x] `OrderEventProducer`: after the order transaction commits (`TransactionSynchronizationManager`), publishes (1) `OrderCreatedEvent` to `order-events-exchange` with routing key `order.created` and an AMQP message priority derived from `Order.priority`, publisher confirms + mandatory returns enabled; (2) the same notification payload to `order-notifications-exchange`; (3) a copy to `order-cancellation-wait-queue` with a per-message TTL
- [x] `EmailNotificationConsumer`/`SmsNotificationConsumer` (`@RabbitListener`, one per fanout queue): log what each channel would send
- [x] `OrderCancellationConsumer` (`@RabbitListener` on `order-cancellation-queue`): reloads the order, flips `status` to `CANCELLED` only if it is still `PENDING`, no-ops otherwise
- [x] Unit, controller and messaging tests, including fanout delivery to both notification queues and a short-TTL test proving the cancellation path fires

### Configuration notes

- **`Product.stockQuantity` is a cache, documented as such in the entity's Javadoc.** It is never updated by `inventory-service` calling back; there is no such call in this tutorial. It can drift from `inventory-service`'s authoritative count under concurrent orders; this is named explicitly rather than hidden, as the direct consequence of choosing "event-only, no synchronous call" in [Why only two services](#why-only-two-services-and-what-is-deliberately-left-out).
- **`order-service` never consumes `order-events-exchange`.** It declares the exchange it publishes stock-decrement events to, but no queue on it; running it alone, without `inventory-service`, still works end-to-end for every endpoint except the eventual stock decrement, which simply never happens until a consumer is listening. A useful thing to demonstrate by stopping `inventory-service` and watching messages accumulate in RabbitMQ's management UI. It does, however, consume its own fanout notification queues and its own cancellation queue; those are entirely internal to `order-service`.
- **Priority only affects ordering under backlog, not correctness.** Marking an order `EXPRESS` changes how soon RabbitMQ offers its event to a free consumer when the queue is backed up; it changes nothing if the queue is already empty. This distinction is worth calling out explicitly in a demo, for example by pausing `inventory-service`, queuing several `STANDARD` orders followed by one `EXPRESS` order, then resuming the consumer and watching which one is decremented first.
- **The TTL cancellation queue is independent of the actual order lifecycle.** This tutorial has no "confirm" step, so every order is auto-cancelled after the TTL unless something external changes its `status` first; the point is to demonstrate the TTL+DLX mechanism, not to model a realistic cancellation policy.

## feature/inventory-service

### Endpoints

| Method | URL | Description | Access |
|---|---|---|---|
| GET | `/api/v1/stock/{productId}` | Current authoritative stock level for a product | Authenticated (same JWT `order-service` issued) |

### Tasks

- [x] `Stock` entity + repository, migration `V1__init_schema.sql` (seeded with plausible product ids, see note below: `order-service`'s own seed data does not exist yet)
- [x] `RabbitMQConfig`: `stock-decrement-queue` declared as a **classic durable queue** (not quorum: see configuration note below) with `x-max-priority` (10), `x-dead-letter-exchange`/`x-dead-letter-routing-key` arguments, bound to `order-events-exchange` on `order.created`, plus the dead-letter topology (`order-events-dlx`, `order-events-dlq`)
- [x] `SimpleRabbitListenerContainerFactory`: `AcknowledgeMode.MANUAL`, a small explicit `prefetch-count`, retry advice (bounded attempts, backoff) ending in `RejectAndDontRequeueRecoverer`
- [x] `OrderEventConsumer` (`@RabbitListener` on `stock-decrement-queue`): calls `StockService.decrementStock(productId, quantity)`, acks manually on success
- [x] `StockService`/`StockServiceImpl`: decrements `stock_quantity`, throws a business exception if it would go negative (uncaught here, so the message is left unacked and dead-lettered by the listener's retry advice: a negative decrement is not retried, since retrying would never succeed)
- [x] `OrderEventDlqConsumer`: consumes `order-events-dlq`, logs the final failure including the `x-death` header
- [x] `JwtAuthFilter`/`SecurityConfig`: validates the bearer JWT using the same `common-lib` `JwtService` and the same `JWT_SECRET` value as `order-service`. **No login endpoint, no `users` table, no dependency on `order-service` being reachable** to validate a token
- [x] `StockController`/`StockService.findByProductId`: the one read endpoint
- [x] Unit, controller, and messaging tests (manual ack happy path, DLQ routing on a simulated exception, `EXPRESS` events overtaking queued `STANDARD` ones under backlog)

### Configuration notes

- **`stock-decrement-queue` is a classic queue, not a quorum queue.** RabbitMQ rejects the `x-max-priority` argument on a quorum queue at declare time (`PRECONDITION_FAILED`), verified against a real RabbitMQ 3.13 broker: quorum queues have no message-priority feature at all, so the two cannot coexist on one queue. Between the two concepts this queue was meant to demonstrate, priority ordering under backlog was kept, since `OrderEventProducer` (`feature/order-service`) already sets the AMQP message priority from `Order.priority`; the quorum/Raft-replication durability guarantee is not demonstrated on this queue as a result; see also the [RabbitMQ fundamentals](#rabbitmq-fundamentals) section.
- **This is the only place `stock_quantity` is ever decremented.** `order-service`'s cached copy is read-only input to a business check; the authoritative write lives here, exactly once, in `StockServiceImpl`.
- **At-least-once delivery means `decrementStock` can run more than once for the same order.** This tutorial does not implement idempotency (e.g. a processed-order-ids table on this side); called out as a known, deliberate limitation, consistent with the rest of the series.
- **No login here on purpose.** The JWT validation filter is intentionally the *only* security artifact in this service; proving the token survives the service boundary is the whole point of the [Authentication](#authentication) section, and adding a second login endpoint here would undercut that.
- **`stock.product_id` is seeded with plausible values, not synchronized.** `order-service`'s own `V1__init_schema.sql` seeds no product rows, so `inventory-service`'s `V1__init_schema.sql` seeds `stock` with plausible ids (1, 2, 3) instead, documented in the migration's own SQL comment. A product created later in `order-service` has no corresponding `stock` row until one is added here by hand: a real limitation of a two-service, event-only design, named rather than hidden.
- **`x-max-priority` only has an effect while the queue has a backlog.** With no messages waiting, RabbitMQ delivers in publish order regardless of priority; the priority argument only changes which message is offered next once more than one is sitting in the queue.

## feature/integration

### Tasks

- [x] A black box integration spec, `OrderInventoryIntegrationTest` in the new `integration-tests`
      module, that drives both services over HTTP (plus RabbitMQ's own management HTTP API for
      the assertions no HTTP endpoint can answer) against `docker-compose.it.yml`, a dedicated,
      self-contained compose file started by Testcontainers' `ComposeContainer` for the test's
      lifetime: the preferred true black-box approach, over booting both
      `@SpringBootApplication`s in one JVM. `docker-compose.it.yml` brings its own throwaway
      postgres and rabbitmq rather than one shared Testcontainers RabbitMQ/Postgres pair, since
      the root `docker-compose.yml` reuses an already-running shared postgres container a test
      (or CI) cannot assume exists
- [x] End-to-end scenario: register → login → create an order for a known product → poll
      `inventory-service`'s stock endpoint (same JWT) until the decrement is observed → assert
      the new `stock_quantity`
- [x] A second scenario exercising the dead-letter path: an order whose quantity order-service's
      own cached `Product.stockQuantity` accepts but inventory-service's lower authoritative
      stock cannot (the README's accepted staleness/drift trade-off), asserting the message
      lands in `order-events-dlq` and the stock is left untouched
- [x] A third scenario exercising fanout: create an order, assert both
      `order-email-notification-queue` and `order-sms-notification-queue` each receive their own
      copy of the notification
- [x] A fourth scenario exercising the TTL+DLX cancellation path: create an order against a short
      8 second test-only `app.order-cancellation-ttl-ms` (versus the 15 minute production
      default), wait past it, assert the order's `status` becomes `CANCELLED`
- [x] A fifth scenario exercising priority: queue several `STANDARD` orders while
      `inventory-service`'s listener connection is forcibly closed through RabbitMQ's management
      API (this test's black-box stand-in for pausing a `@RabbitListener` container from outside
      its own process), then one `EXPRESS` order, and assert the `EXPRESS` order's stock is
      decremented first

`docker-compose.yml` and `.env.example` already exist from `feature/core-architecture` and are
untouched by this branch; `docker-compose.it.yml` is new, built specifically for
`OrderInventoryIntegrationTest`, reusing both services' existing Dockerfiles.

## Bonus: RPC over AMQP (optional)

Everything above stays event-driven on purpose: `order-service` never waits on a reply from `inventory-service`, and the cached/authoritative stock drift is named as an accepted trade-off in [Why only two services](#why-only-two-services-and-what-is-deliberately-left-out). This bonus branch exists only to show the alternative, request/reply over AMQP, known as RPC, so the contrast is concrete instead of hypothetical, without touching the main flow.

- RabbitMQ has no native RPC primitive; the pattern is built from plain messaging: the requester sets the `correlationId` and `replyTo` properties on the request message, then waits on a reply carrying the same `correlationId` on the queue named by `replyTo`.
- Spring AMQP's `RabbitTemplate.convertSendAndReceive(...)` implements this using RabbitMQ's **direct reply-to** feature (the pseudo-queue `amq.rabbitmq.reply-to`), so no temporary queue needs to be declared or cleaned up by hand.
- `inventory-service` adds `StockCheckRpcConsumer`, a `@RabbitListener` on a small `stock-check-rpc-queue`, that reads the live `stock_quantity` and returns it as the reply payload.
- `order-service` adds an optional `StockCheckRpcClient` that calls `convertSendAndReceive(...)` with a short timeout and falls back to the cached `Product.stockQuantity` if the call times out, which is itself a useful lesson: RPC over AMQP reintroduces synchronous coupling and a timeout/fallback story, the exact cost the rest of this tutorial avoids by staying event-only.

### Tasks

- [x] `inventory-service`: `stock-check-rpc-queue` (classic queue, no DLX needed for a short-lived request) and `StockCheckRpcConsumer`
- [x] `order-service`: `StockCheckRpcClient` using `RabbitTemplate.convertSendAndReceive(...)`, a short reply timeout, and a documented fallback to the cached value on timeout
- [x] A test proving a request gets the live stock back (`StockCheckRpcConsumerTest`, inventory-service, against a real seeded `stock_quantity`), and a second test proving a timeout (no responder, the externally observable equivalent of a paused listener) falls back correctly (`StockCheckRpcClientTest`, order-service)
- [x] A short note in the branch's own description explaining why this stays off the main order flow rather than replacing the cached stock check: see `StockCheckRpcClient`'s own Javadoc, and the paragraph above this checklist. `StockCheckRpcClient` is never called from `OrderServiceImpl.create`; it exists only as a demonstrated, tested pattern

## Order of work

Every `feature/**` branch is created from `develop` and merged back into `develop` via its own Pull Request; `master` only ever receives a single Pull Request, from `develop`, once the branches below have landed there.

1. `feature/core-architecture`, branched from `develop` → Pull Request to `develop`
2. `feature/order-service` (depends on `core-architecture`), branched from `develop` → Pull Request to `develop`
3. `feature/inventory-service` (depends on `core-architecture`; independent of `order-service` at the code level, dependent on it only via the `OrderCreatedEvent` contract and the shared `JWT_SECRET`), branched from `develop` → Pull Request to `develop`
4. `feature/integration` (depends on both services), branched from `develop` → Pull Request to `develop`
5. `develop` → single Pull Request to `master`
6. `feature/rpc-bonus` (optional, depends on both services), branched from `develop` → Pull Request to `develop` whenever it is picked up; not required to reach `master`

## Code conventions

- Root packages: `com.edgareldy.springrabbitmqtutorial.common`, `.orderservice`, `.inventoryservice`. Never a class reaching from one service's package into another's
- DTOs: Java `record`
- **Contract/implementation services**: interface at the root of `service/`, implementation in `service/impl/`, in both services
- Every controller returns an `ApiResponse<T>` from `common-lib`
- `OrderCreatedEvent` (from `common-lib`) is the *only* class both services' main code depends on in common besides `ApiResponse<T>`/exceptions/`JwtService`. No shared entity, no shared repository, ever
- Any message publication triggered by a database write happens **after the transaction commits**, never before
- `JWT_SECRET` is read from the environment in both services, never hardcoded, never logged

## Concepts covered

- Two-service, database-per-service decomposition, without the wider Spring Cloud stack
- All four built-in exchange types named and contrasted; topic and fanout actually declared and used
- Exchanges, queues and bindings declared on the consumer side, not the producer
- RabbitMQ producer (`RabbitTemplate`, publisher confirms and returns) in one service
- RabbitMQ consumer (`@RabbitListener`, manual acknowledgement, prefetch tuning) in a different one
- Fanout broadcast to multiple independent queues from a single publish
- Dead-letter exchange and queue, used for two distinct purposes: retry/error-handling and TTL-based scheduling
- Quorum queues and priority queues (`x-max-priority`), and what priority does and does not guarantee
- Request/reply (RPC) over AMQP using direct reply-to, kept as an optional, clearly-scoped alternative to the event-driven default
- A JWT issued by one service and validated, statelessly, by a completely independent one
- The accepted staleness/drift trade-off of an event-only (no synchronous call) integration
- Spring Data JPA, DTOs, MapStruct, validation, centralized exception handling, shared via a narrow common library
- Messaging and cross-service integration tests (Testcontainers RabbitMQ + Postgres)
- API documentation (OpenAPI / Swagger UI) per service
- Observability (Actuator) per service
- Containerization (Docker, docker-compose, RabbitMQ management UI)
- Continuous integration (GitHub Actions, one job per service)

## How to follow this tutorial

1. Clone the repository and check out `develop`
2. Follow the branches in order: `feature/core-architecture` → `feature/order-service` → `feature/inventory-service` → `feature/integration`
3. Copy `.env.example` to `.env` and fill in `JWT_SECRET` and the database/RabbitMQ variables
4. Run `docker-compose up` (PostgreSQL + RabbitMQ + both services)
5. Register and log in via `order-service`'s Swagger UI (`http://localhost:8080/swagger-ui.html`), place an order, then call `inventory-service`'s stock endpoint (`http://localhost:8081/swagger-ui.html`) with the **same bearer token** to watch the stock drop
6. Open the RabbitMQ management UI at `http://localhost:15672` (default dev credentials `guest`/`guest`) to watch the topic exchange, the fanout exchange and its two notification queues, the priority queue, and the dead-letter/cancellation queues in real time
7. Optionally check out `feature/rpc-bonus` to compare the request/reply style against the event-driven flow used everywhere else
