package com.eightbyte.fd_service.connector;

import com.eightbyte.fd_service.client.BankHttpClient;
import com.eightbyte.fd_service.dto.response.BankTransactionResponse;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class BankConnector {

    private final BankHttpClient bankHttpClient;

    public BankConnector(BankHttpClient bankHttpClient) {
        this.bankHttpClient = bankHttpClient;
    }

    // Status lookup is intentionally not included in the create breaker.
    public BankTransactionResponse getTransaction(String transactionRef) {
        return bankHttpClient.getTransaction(transactionRef);
    }

    // Protect the bank's create operation.
    @CircuitBreaker(name = "bankCreate")
    public BankTransactionResponse createTransaction(
            String transactionRef,
            String sourceAccount,
            BigDecimal amount) {

        return bankHttpClient.createTransaction(
                transactionRef,
                sourceAccount,
                amount
        );
    }
}