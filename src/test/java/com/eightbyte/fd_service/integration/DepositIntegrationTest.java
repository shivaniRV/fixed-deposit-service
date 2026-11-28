
package com.eightbyte.fd_service.integration;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
class DepositIntegrationTest {

    private static final String BASE_URL = "http://localhost:8080";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    @Test
    void shouldCreateDepositThroughRealHttpFlow() throws Exception {

        HttpResponse<String> response = createDeposit(
                "1234567890", "100.00", uniqueKey());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"status\":\"SUCCESS\""));
        assertTrue(response.body().contains("XXXXXX7890"));
    }

    @Test
    void shouldReturnSameTransactionForDuplicateRequest() throws Exception {

        String idempotencyKey = uniqueKey();

        HttpResponse<String> firstResponse = createDeposit(
                "1234567890", "100.00", idempotencyKey);

        HttpResponse<String> secondResponse = createDeposit(
                "1234567890", "100.00", idempotencyKey);

        assertEquals(200, firstResponse.statusCode());
        assertEquals(200, secondResponse.statusCode());

        String firstRef = extractTransactionRef(firstResponse.body());
        String secondRef = extractTransactionRef(secondResponse.body());

        assertNotNull(firstRef);
        assertEquals(firstRef, secondRef);
    }

    @Test
    void shouldReturnFailedWhenBankRejectsDeposit() throws Exception {

        HttpResponse<String> response = createDeposit(
                "1234567890", "13.00", uniqueKey());

        assertEquals(200, response.statusCode());
        assertTrue(response.body().contains("\"status\":\"FAILED\""));
    }

    @Test
    void shouldReturnPendingOnBankTimeoutAndAllowStatusLookup()
            throws Exception {

        HttpResponse<String> createResponse = createDeposit(
                "1234567890", "999.00", uniqueKey());

        assertEquals(202, createResponse.statusCode());
        assertTrue(createResponse.body().contains("\"status\":\"PENDING\""));

        String transactionRef =
                extractTransactionRef(createResponse.body());

        assertNotNull(transactionRef);

        // The fake bank saves the transaction before delaying its response.
        // Its status can therefore be checked after the create call times out.
        HttpResponse<String> statusResponse =
                getDeposit(transactionRef);

        assertEquals(200, statusResponse.statusCode());
        assertTrue(statusResponse.body().contains("\"status\":\"SUCCESS\""));
    }

    @Test
    void shouldReturnNotFoundForUnknownTransaction() throws Exception {

        HttpResponse<String> response =
                getDeposit("UNKNOWN-" + UUID.randomUUID());

        assertEquals(404, response.statusCode());
        assertTrue(response.body().contains("\"status\":\"NOT_FOUND\""));
    }

    @Test
    void shouldRejectInvalidDepositRequest() throws Exception {

        String body = """
                {
                    "sourceAccountNumber": "1234567890",
                    "amount": 0,
                    "tenureMonths": 12
                }
                """;

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/v1/deposits"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .header("X-Client-Id", "integration-test")
                .header("Idempotency-Key", uniqueKey())
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        HttpResponse<String> response = httpClient.send(
                request, HttpResponse.BodyHandlers.ofString());

        assertEquals(400, response.statusCode());
    }

    private HttpResponse<String> createDeposit(
            String accountNumber,
            String amount,
            String idempotencyKey) throws Exception {

        String body = """
                {
                    "sourceAccountNumber": "%s",
                    "amount": %s,
                    "tenureMonths": 12
                }
                """.formatted(accountNumber, amount);

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/v1/deposits"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .header("X-Client-Id", "integration-test")
                .header("Idempotency-Key", idempotencyKey)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        return httpClient.send(
                request, HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> getDeposit(
            String transactionRef) throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(BASE_URL + "/v1/deposits/" + transactionRef))
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();

        return httpClient.send(
                request, HttpResponse.BodyHandlers.ofString());
    }

    private String uniqueKey() {
        return "integration-" + UUID.randomUUID();
    }

    private String extractTransactionRef(String responseBody) {

        Pattern pattern =
                Pattern.compile("\"transactionRef\"\\s*:\\s*\"([^\"]+)\"");

        Matcher matcher = pattern.matcher(responseBody);

        if (matcher.find()) {
            return matcher.group(1);
        }

        return null;
    }
}
