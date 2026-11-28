
# Fixed Deposit Service

A RESTful Fixed Deposit Service built using Java 26 and Spring Boot 4.0.10. The application handles fixed-deposit creation requests, communicates with a simulated external bank over HTTP, and provides transaction status lookup.

## Features

- REST APIs for fixed-deposit creation and transaction status lookup.
- Idempotency using Client ID and Idempotency Key.
- Deterministic transaction reference generation.
- Status-first duplicate transaction detection.
- External bank communication using Spring RestClient.
- Connection and response timeout handling.
- Resilience4j Circuit Breaker integration.
- Retry handling for transaction status GET requests.
- PENDING response handling for bank creation timeouts.
- Request validation using Jakarta Bean Validation.
- Centralized exception handling.
- Source account number masking and structured logging.
- Actuator endpoints for circuit-breaker monitoring.
- Unit, controller, and integration tests.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java 26 | Programming language |
| Spring Boot 4.0.10 | Application framework |
| Spring Web MVC | REST API development |
| Spring RestClient | External HTTP communication |
| Resilience4j | Circuit breaker |
| Spring Boot Actuator | Monitoring |
| Jakarta Validation | Request validation |
| JUnit 5 | Testing |
| Mockito | Unit testing and mocking |
| Maven | Build management |

## Architecture

The application follows a layered architecture:

```text
Client
  |
  v
DepositController
  |
  v
DepositService
  |
  v
BankConnector
  |
  v
BankHttpClient
  |
  | HTTP Communication
  v
FakeBankController
```

### Main Components

- **DepositController:** Exposes REST endpoints for creating deposits and retrieving transaction status.
- **DepositService:** Implements business logic, idempotency, timeout handling, and response mapping.
- **BankConnector:** Integrates Resilience4j Circuit Breaker with bank transaction creation.
- **BankHttpClient:** Performs HTTP communication with the external bank service.
- **FakeBankController:** Simulates an external bank using HTTP endpoints and in-memory transaction storage.
- **TransactionReferenceGenerator:** Generates deterministic transaction references.
- **GlobalExceptionHandler:** Handles application exceptions and provides consistent API error responses.
- **RestClientConfig:** Configures HTTP client connection and response timeouts.

## API Documentation

### 1. Create Fixed Deposit

**Endpoint:** `POST /v1/deposits`

**Headers:**

```http
Content-Type: application/json
X-Client-Id: client-123
Idempotency-Key: request-123
```

**Request Body:**

```json
{
  "sourceAccountNumber": "1234567890",
  "amount": 100.00,
  "tenureMonths": 12
}
```

**Successful Response:**

```json
{
  "transactionRef": "generated-reference",
  "status": "SUCCESS",
  "message": "Transaction successful",
  "maskedSourceAccount": "XXXXXX7890"
}
```

Possible HTTP responses:

| Status | Description |
|---|---|
| 200 OK | Deposit processed |
| 202 Accepted | Bank response timed out; transaction is pending |
| 400 Bad Request | Invalid request or missing required headers |
| 503 Service Unavailable | Bank status verification failed or circuit breaker is open |

### 2. Get Fixed Deposit Status

**Endpoint:** `GET /v1/deposits/{transactionRef}`

Example:

```http
GET /v1/deposits/generated-reference
```

Possible responses:

- `200 OK` – Transaction found.
- `404 Not Found` – Transaction does not exist.
- `503 Service Unavailable` – Bank status service unavailable.

## Idempotency

The service uses `X-Client-Id` and `Idempotency-Key` to generate a deterministic transaction reference.

Before creating a new transaction, the service checks the bank for an existing transaction with that reference.

- If the transaction exists, its existing status is returned.
- If it does not exist, the service proceeds with creation.
- If the status lookup fails, the service does not blindly create another transaction.

This helps prevent duplicate deposit creation when clients retry requests.

## Circuit Breaker

Resilience4j Circuit Breaker protects the bank transaction creation operation.

The circuit breaker has three states:

- **CLOSED:** Requests are allowed and failures are monitored.
- **OPEN:** Requests are rejected to avoid calling an unhealthy bank service.
- **HALF_OPEN:** A limited number of trial requests are allowed to check service recovery.

### Configuration

| Property | Value |
|---|---|
| Sliding window type | COUNT_BASED |
| Sliding window size | 5 |
| Minimum number of calls | 5 |
| Failure rate threshold | 100% |
| Open-state wait duration | 30 seconds |
| Half-open permitted calls | 2 |

The circuit breaker records configured bank timeout and HTTP 503 exceptions.

## Timeout Handling

The HTTP client uses:

- Connection timeout: 2 seconds.
- Response timeout: 2 seconds.

A bank creation POST request is not automatically retried after a timeout because the bank may already have processed the transaction.

Instead, the service returns `202 Accepted` with status `PENDING` and the transaction reference. The client can later retrieve the final transaction status.

The transaction-status GET operation has a single retry for a resource-access failure.

## Fake Bank Simulation

The FakeBankController simulates an external bank through actual HTTP endpoints.

| Method | Endpoint | Description |
|---|---|---|
| POST | `/fake-bank/fd` | Create bank transaction |
| GET | `/fake-bank/transactions/{transactionRef}` | Retrieve bank transaction status |

The fake bank uses `ConcurrentHashMap` for in-memory transaction storage.

### Test Scenarios

The fake bank supports the following amount-based scenarios:

| Amount | Simulated Behaviour |
|---|---|
| 100 | Successful transaction |
| 13 | Failed transaction due to insufficient funds |
| 500 | HTTP 503 Service Unavailable |
| 999 | Saves SUCCESS and delays response to simulate a timeout |

These values are used only for assignment testing and simulation.

## Monitoring

Spring Boot Actuator exposes the following endpoints:

```http
GET /actuator/health
GET /actuator/circuitbreakers
GET /actuator/circuitbreakerevents
```

These endpoints help inspect application health, circuit-breaker state, and circuit-breaker events.

## Project Structure

```text
fd-service
├── src
│   ├── main
│   │   ├── java/com/eightbyte/fd_service
│   │   │   ├── client
│   │   │   ├── config
│   │   │   ├── connector
│   │   │   ├── controller
│   │   │   ├── dto
│   │   │   │   ├── request
│   │   │   │   └── response
│   │   │   ├── exception
│   │   │   ├── service
│   │   │   └── util
│   │   └── resources
│   │       └── application.properties
│   └── test
│       └── java/com/eightbyte/fd_service
│           ├── controller
│           ├── integration
│           └── service
├── pom.xml
└── README.md
```

## Prerequisites

- Java 26
- Maven (or the included Maven Wrapper)
- IntelliJ IDEA or another Java IDE

## Run the Application

On Windows PowerShell:

```powershell
.\mvnw.cmd spring-boot:run
```

Application URL:

```text
http://localhost:8080
```

## Run Tests

Execute all unit, controller, and integration tests:

```powershell
.\mvnw.cmd clean test
```

Build the application:

```powershell
.\mvnw.cmd clean package
```

## Design Considerations

- Constructor-based dependency injection is used.
- The bank is accessed through HTTP rather than direct Java method calls.
- The fake bank uses in-memory storage; no database is required for this assignment.
- Idempotency is implemented through deterministic transaction references and status-first verification.
- Bank creation POST requests are not blindly retried after timeouts.
- Sensitive account information is masked in API responses and logs.
