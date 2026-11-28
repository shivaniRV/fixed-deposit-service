
package com.eightbyte.fd_service.service;

import com.eightbyte.fd_service.connector.BankConnector;
import com.eightbyte.fd_service.dto.request.CreateDepositRequest;
import com.eightbyte.fd_service.dto.response.BankTransactionResponse;
import com.eightbyte.fd_service.dto.response.DepositResponse;
import com.eightbyte.fd_service.util.TransactionReferenceGenerator;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DepositServiceTest {

    @Mock
    private BankConnector bankConnector;

    @Mock
    private TransactionReferenceGenerator referenceGenerator;

    @InjectMocks
    private DepositService depositService;

    private final String transactionRef = "FD123456789012345678";
    private final String clientId = "test-client";
    private final String idempotencyKey = "test-key";
    private final String accountNumber = "123456789012";

    private CreateDepositRequest request;

    @BeforeEach
    void setUp() {
        request = new CreateDepositRequest(
                accountNumber,
                new BigDecimal("100.00"),
                12
        );
    }

    @Test
    void shouldCreateDepositSuccessfully() {

        when(referenceGenerator.generate(clientId, idempotencyKey))
                .thenReturn(transactionRef);

        when(bankConnector.getTransaction(transactionRef))
                .thenReturn(null);

        when(bankConnector.createTransaction(
                eq(transactionRef),
                eq(accountNumber),
                eq(new BigDecimal("100.00"))))
                .thenReturn(successResponse());

        DepositResponse response = depositService.createDeposit(
                clientId, idempotencyKey, request);

        assertNotNull(response);
        assertEquals(transactionRef, response.transactionRef());
        assertEquals("SUCCESS", response.status());
        assertEquals("XXXXXX9012", response.maskedSourceAccount());

        verify(bankConnector).getTransaction(transactionRef);
        verify(bankConnector).createTransaction(
                transactionRef, accountNumber, new BigDecimal("100.00"));
    }

    @Test
    void shouldReturnExistingTransactionForDuplicateRequest() {

        when(referenceGenerator.generate(clientId, idempotencyKey))
                .thenReturn(transactionRef);

        when(bankConnector.getTransaction(transactionRef))
                .thenReturn(successResponse());

        DepositResponse response = depositService.createDeposit(
                clientId, idempotencyKey, request);

        assertEquals(transactionRef, response.transactionRef());
        assertEquals("SUCCESS", response.status());

        verify(bankConnector).getTransaction(transactionRef);
        verify(bankConnector, never()).createTransaction(
                anyString(), anyString(), any(BigDecimal.class));
    }

    @Test
    void shouldReturnFailedWhenBankRejectsTransaction() {

        when(referenceGenerator.generate(clientId, idempotencyKey))
                .thenReturn(transactionRef);

        when(bankConnector.getTransaction(transactionRef))
                .thenReturn(null);

        when(bankConnector.createTransaction(
                anyString(), anyString(), any(BigDecimal.class)))
                .thenReturn(failedResponse());

        DepositResponse response = depositService.createDeposit(
                clientId, idempotencyKey, request);

        assertEquals("FAILED", response.status());
        assertEquals("INSUFFICIENT_FUNDS", response.message());
    }

    @Test
    void shouldReturnPendingWhenBankRequestTimesOut() {

        when(referenceGenerator.generate(clientId, idempotencyKey))
                .thenReturn(transactionRef);

        when(bankConnector.getTransaction(transactionRef))
                .thenReturn(null);

        when(bankConnector.createTransaction(
                anyString(), anyString(), any(BigDecimal.class)))
                .thenThrow(new ResourceAccessException("Request timed out"));

        DepositResponse response = depositService.createDeposit(
                clientId, idempotencyKey, request);

        assertEquals("PENDING", response.status());
        assertEquals(transactionRef, response.transactionRef());
    }

    @Test
    void shouldNotCreateDepositWhenStatusCheckFails() {

        when(referenceGenerator.generate(clientId, idempotencyKey))
                .thenReturn(transactionRef);

        when(bankConnector.getTransaction(transactionRef))
                .thenThrow(new ResourceAccessException("Bank unavailable"));

        assertThrows(
                ResponseStatusException.class,
                () -> depositService.createDeposit(
                        clientId, idempotencyKey, request)
        );

        verify(bankConnector, never()).createTransaction(
                anyString(), anyString(), any(BigDecimal.class));
    }

    @Test
    void shouldReturnNotFoundWhenTransactionDoesNotExist() {

        when(bankConnector.getTransaction(transactionRef))
                .thenReturn(null);

        DepositResponse response =
                depositService.getDeposit(transactionRef);

        assertEquals(transactionRef, response.transactionRef());
        assertEquals("NOT_FOUND", response.status());
    }

    @Test
    void shouldReturnExistingDepositStatus() {

        when(bankConnector.getTransaction(transactionRef))
                .thenReturn(successResponse());

        DepositResponse response =
                depositService.getDeposit(transactionRef);

        assertEquals("SUCCESS", response.status());
        assertEquals(transactionRef, response.transactionRef());
    }

    @Test
    void shouldThrowExceptionWhenStatusLookupFails() {

        when(bankConnector.getTransaction(transactionRef))
                .thenThrow(new ResourceAccessException("Bank unavailable"));

        assertThrows(
                ResponseStatusException.class,
                () -> depositService.getDeposit(transactionRef)
        );
    }

    private BankTransactionResponse successResponse() {
        return new BankTransactionResponse(
                transactionRef,
                "SUCCESS",
                "Transaction successful",
                new BigDecimal("100.00")
        );
    }

    private BankTransactionResponse failedResponse() {
        return new BankTransactionResponse(
                transactionRef,
                "FAILED",
                "INSUFFICIENT_FUNDS",
                new BigDecimal("100.00")
        );
    }
}
