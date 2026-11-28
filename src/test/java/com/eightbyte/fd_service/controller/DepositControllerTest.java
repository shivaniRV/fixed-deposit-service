
package com.eightbyte.fd_service.controller;

import com.eightbyte.fd_service.dto.response.DepositResponse;
import com.eightbyte.fd_service.service.DepositService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DepositController.class)
class DepositControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DepositService depositService;

    private final String clientId = "controller-test-client";
    private final String idempotencyKey = "controller-test-key";

    private final String requestBody = """
            {
                "sourceAccountNumber": "123456789012",
                "amount": 100.00,
                "tenureMonths": 12
            }
            """;

    @Test
    void shouldReturn200WhenDepositIsSuccessful() throws Exception {

        when(depositService.createDeposit(
                anyString(), anyString(), any()))
                .thenReturn(new DepositResponse(
                        "FD123456789",
                        "SUCCESS",
                        "Transaction successful",
                        "XXXXXX9012"
                ));

        mockMvc.perform(post("/v1/deposits")
                        .header("X-Client-Id", clientId)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"))
                .andExpect(jsonPath("$.transactionRef").value("FD123456789"));
    }

    @Test
    void shouldReturn202WhenDepositIsPending() throws Exception {

        when(depositService.createDeposit(
                anyString(), anyString(), any()))
                .thenReturn(new DepositResponse(
                        "FD123456789",
                        "PENDING",
                        "Bank response timed out",
                        "XXXXXX9012"
                ));

        mockMvc.perform(post("/v1/deposits")
                        .header("X-Client-Id", clientId)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    void shouldReturn400WhenClientIdIsMissing() throws Exception {

        mockMvc.perform(post("/v1/deposits")
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400WhenIdempotencyKeyIsMissing() throws Exception {

        mockMvc.perform(post("/v1/deposits")
                        .header("X-Client-Id", clientId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldReturn400WhenAmountIsInvalid() throws Exception {

        String invalidBody = """
                {
                    "sourceAccountNumber": "123456789012",
                    "amount": 0.50,
                    "tenureMonths": 12
                }
                """;

        mockMvc.perform(post("/v1/deposits")
                        .header("X-Client-Id", clientId)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(depositService);
    }

    @Test
    void shouldReturn400WhenTenureIsInvalid() throws Exception {

        String invalidBody = """
                {
                    "sourceAccountNumber": "123456789012",
                    "amount": 100.00,
                    "tenureMonths": 0
                }
                """;

        mockMvc.perform(post("/v1/deposits")
                        .header("X-Client-Id", clientId)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidBody))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(depositService);
    }

    @Test
    void shouldReturn200WhenDepositIsFound() throws Exception {

        when(depositService.getDeposit("FD123456789"))
                .thenReturn(new DepositResponse(
                        "FD123456789",
                        "SUCCESS",
                        "Transaction successful",
                        null
                ));

        mockMvc.perform(get("/v1/deposits/FD123456789"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SUCCESS"));
    }

    @Test
    void shouldReturn404WhenDepositIsNotFound() throws Exception {

        when(depositService.getDeposit("FD000000000"))
                .thenReturn(new DepositResponse(
                        "FD000000000",
                        "NOT_FOUND",
                        "Transaction not found",
                        null
                ));

        mockMvc.perform(get("/v1/deposits/FD000000000"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value("NOT_FOUND"));
    }
}
