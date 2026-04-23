# Warehouse Platform

A production-grade **Spring Boot 3 / Java 17** microservice demonstrating clean architecture,
event-driven design, and comprehensive testing — built as part of a backend engineering portfolio.

> Domain: Warehouse shipment lifecycle management  
> Stack: Java 17 · Spring Boot 3.2 · Spring Data JPA · H2 (dev) / PostgreSQL (prod) · JUnit 5 · Mockito · AssertJ

---

## Java 17 features demonstrated

| Feature | Where |
|---|---|
| **Records** | `ShipmentDtos.java` — `CreateShipmentRequest`, `ShipmentResponse`, `ShipmentSummary` as immutable records with Bean Validation and compact constructors |
| **Sealed interfaces** | `WarehouseEvent.java` — `ShipmentCreated`, `ShipmentStatusChanged`, `ShipmentCancelled` as permitted subtypes |
| **Pattern matching switch** | `WarehouseEvent.describe()` — exhaustive, compiler-enforced switch over sealed subtypes |
| **Switch expressions in enums** | `ShipmentStatus.displayLabel()` — no fall-through, no default needed |
| **`String.formatted()`** | Throughout — replaces `String.format()` |
| **`Stream.toList()`** | Service layer — unmodifiable list shorthand |

---

## Architecture

```
┌─────────────────────────────────────────────────┐
│                   REST Client                   │
└────────────────────┬────────────────────────────┘
                     │ HTTP
┌────────────────────▼────────────────────────────┐
│           ShipmentController (thin)             │
│   Routing · Validation · HTTP status mapping    │
└────────────────────┬────────────────────────────┘
                     │
┌────────────────────▼────────────────────────────┐
│           ShipmentService (business logic)      │
│   State machine · Event publishing · Mapping    │
└──────────┬─────────────────────────┬────────────┘
           │                         │
┌──────────▼──────────┐  ┌──────────▼──────────────┐
│  ShipmentRepository │  │  EventPublisher          │
│  (Spring Data JPA)  │  │  (InMemory → Kafka-ready)│
└─────────────────────┘  └──────────────────────────┘
```

### Key design decisions

**Sealed interface event hierarchy** — `WarehouseEvent` is a sealed interface with three record
subtypes. Pattern matching switch at the consumer site means the compiler flags any unhandled
event type at build time — no silent failures.

**EventPublisher abstraction** — the service depends on the `EventPublisher` interface, not the
implementation. Swapping the in-memory publisher for a Kafka publisher is a single bean change
with zero service-layer modifications.

**State machine in the domain** — `ShipmentStatus.canTransitionTo()` encodes valid transitions.
Invalid transitions throw `IllegalStateException` in the entity, not in the service or controller.
Domain rules live in the domain.

**ProblemDetail error responses** — `GlobalExceptionHandler` returns RFC 7807-compliant
`ProblemDetail` responses for all error scenarios. Machine-readable, client-friendly.

---

## API reference

| Method | URL | Description |
|---|---|---|
| `POST` | `/api/v1/shipments` | Create a new shipment |
| `GET` | `/api/v1/shipments/{trackingNumber}` | Get shipment by tracking number |
| `GET` | `/api/v1/shipments/active` | List all active (non-terminal) shipments |
| `GET` | `/api/v1/shipments?status=IN_TRANSIT` | Filter by status |
| `PATCH` | `/api/v1/shipments/{trackingNumber}/status` | Transition to a new status |
| `DELETE` | `/api/v1/shipments/{trackingNumber}?reason=...` | Cancel shipment |

### Shipment lifecycle

```
              ┌───────────┐
         ┌───►│ PICKED_UP │───┐
         │    └───────────┘   │
┌─────────┐                   ▼
│ CREATED │             ┌────────────┐    ┌───────────┐
└─────────┘             │ IN_TRANSIT │───►│ DELIVERED │ (terminal)
         │              └────────────┘    └───────────┘
         │                   │  ▲
         │              ┌────▼──┴──┐
         │              │ EXCEPTION│
         │              └──────────┘
         │
         └──────────────────────────────► CANCELLED (terminal, from any active state)
```

### Example requests

**Create a shipment**
```bash
curl -X POST http://localhost:8080/api/v1/shipments \
  -H "Content-Type: application/json" \
  -d '{"trackingNumber":"TRK-001","origin":"Amsterdam-WH","destination":"Rotterdam-DC"}'
```

**Transition status**
```bash
curl -X PATCH http://localhost:8080/api/v1/shipments/TRK-001/status \
  -H "Content-Type: application/json" \
  -d '{"status":"PICKED_UP"}'
```

**Cancel shipment**
```bash
curl -X DELETE "http://localhost:8080/api/v1/shipments/TRK-001?reason=Damaged+in+transit"
```

---

## Running the project

```bash
# Clone
git clone https://github.com/Ramprasad22/warehouse-platform.git
cd warehouse-platform

# Run (Java 17+ required)
./mvnw spring-boot:run

# Server starts at http://localhost:8080
# H2 console at  http://localhost:8080/h2-console  (JDBC URL: jdbc:h2:mem:warehousedb)
# Health check:  http://localhost:8080/actuator/health
```

## Running tests

```bash
# All tests
./mvnw test

# Tests with coverage report (target/site/jacoco/index.html)
./mvnw verify
```

---

## Test coverage

| Test class | What it covers |
|---|---|
| `ShipmentServiceTest` | Business logic: create, read, status transitions, cancellation, event publishing, exception paths |
| `ShipmentControllerTest` | HTTP contract: status codes, request validation, error responses (MockMvc, no server) |
| `ShipmentStatusTest` | State machine: valid transitions, terminal states, invalid transitions, parameterised edge cases |

Tests use:
- **JUnit 5** with `@Nested` / `@DisplayName` for readable structure
- **Mockito BDD** (`given/when/then`) for service-layer mocking
- **AssertJ** fluent assertions
- **`@ParameterizedTest`** with `@EnumSource` and `@CsvSource`
- **`@WebMvcTest`** for controller-layer tests without full Spring context

---

## Production considerations

To run in production, set the `prod` Spring profile and provide:

```bash
export DB_URL=jdbc:postgresql://host:5432/warehouse
export DB_USER=warehouse_user
export DB_PASS=<secret>

./mvnw spring-boot:run -Dspring.profiles.active=prod
```

To swap the in-memory event publisher for **Kafka**, implement `EventPublisher` with
`KafkaTemplate` and register it as a `@Primary` bean — zero changes to service logic.

---

## Author

**Ramachandraprasad Dalvi** — Principal Software Engineer  
12+ years · Java/Spring Boot · Distributed Systems · WMS/SCM · GCP · Kafka · Elasticsearch  
[linkedin.com/in/prasad-dalvii](https://linkedin.com/in/prasad-dalvii)
