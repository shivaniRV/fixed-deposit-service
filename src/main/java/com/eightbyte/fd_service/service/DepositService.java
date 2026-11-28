
package com.eightbyte.fd_service.service;

import com.eightbyte.fd_service.connector.BankConnector;
import com.eightbyte.fd_service.dto.request.CreateDepositRequest;
import com.eightbyte.fd_service.dto.response.BankTransactionResponse;
import com.eightbyte.fd_service.dto.response.DepositResponse;
import com.eightbyte.fd_service.util.TransactionReferenceGenerator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class DepositService {

    private static final Logger log =
            LoggerFactory.getLogger(DepositService.class);

    private final BankConnector bankConnector;
    private final TransactionReferenceGenerator referenceGenerator;

    public DepositService(
            BankConnector bankConnector,
            TransactionReferenceGenerator referenceGenerator) {

        this.bankConnector = bankConnector;
        this.referenceGenerator = referenceGenerator;
    }

    public DepositResponse createDeposit(
            String clientId,
            String idempotencyKey,
            CreateDepositRequest request) {

        long startTime = System.nanoTime();

        String transactionRef = referenceGenerator.generate(
                clientId,
                idempotencyKey
        );

        String maskedAccount = maskAccount(
                request.sourceAccountNumber()
        );

        BankTransactionResponse existing;

        // First check the bank's status.
        try {
            existing = bankConnector.getTransaction(transactionRef);

        } catch (ResourceAccessException exception) {

            logRequest(
                    transactionRef,
                    "STATUS_CHECK_FAILED",
                    maskedAccount,
                    startTime
            );

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to verify transaction status with bank. Please retry."
            );
        }

        // If already present, return existing transaction.
        if (existing != null) {

            logRequest(
                    transactionRef,
                    existing.status(),
                    maskedAccount,
                    startTime
            );

            return new DepositResponse(
                    existing.transactionRef(),
                    existing.status(),
                    existing.message(),
                    maskedAccount
            );
        }

        // Create only when the bank confirms NOT FOUND.
        try {

            BankTransactionResponse created =
                    bankConnector.createTransaction(
                            transactionRef,
                            request.sourceAccountNumber(),
                            request.amount()
                    );

            logRequest(
                    transactionRef,
                    created.status(),
                    maskedAccount,
                    startTime
            );

            return new DepositResponse(
                    created.transactionRef(),
                    created.status(),
                    created.message(),
                    maskedAccount
            );

        } catch (ResourceAccessException exception) {

            // Do not retry POST. The bank may have processed it.
            logRequest(
                    transactionRef,
                    "PENDING",
                    maskedAccount,
                    startTime
            );

            return new DepositResponse(
                    transactionRef,
                    "PENDING",
                    "Bank response timed out. Check transaction status later.",
                    maskedAccount
            );
        }
    }

    public DepositResponse getDeposit(String transactionRef) {

        BankTransactionResponse result;

        try {
            result = bankConnector.getTransaction(transactionRef);

        } catch (ResourceAccessException exception) {

            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Unable to retrieve transaction status from bank."
            );
        }

        if (result == null) {
            return new DepositResponse(
                    transactionRef,
                    "NOT_FOUND",
                    "Transaction not found",
                    null
            );
        }

        return new DepositResponse(
                result.transactionRef(),
                result.status(),
                result.message(),
                null
        );
    }

    private String maskAccount(String accountNumber) {

        if (accountNumber == null || accountNumber.length() < 4) {
            return "****";
        }

        return "XXXXXX" +
                accountNumber.substring(accountNumber.length() - 4);
    }

    private void logRequest(
            String transactionRef,
            String outcome,
            String maskedAccount,
            long startTime) {

        long durationMs =
                (System.nanoTime() - startTime) / 1_000_000;

        // Key-value structured logging. Never log the original account number.
        log.atInfo()
                .addKeyValue("transactionRef", transactionRef)
                .addKeyValue("outcome", outcome)
                .addKeyValue("sourceAccount", maskedAccount)
                .addKeyValue("durationMs", durationMs)
                .log("Fixed deposit request processed");
    }
}
