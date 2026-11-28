
package com.eightbyte.fd_service.client;

import com.eightbyte.fd_service.dto.response.BankTransactionResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

@Component
public class BankHttpClient {

    private final RestClient restClient;
    private final String bankBaseUrl;

    public BankHttpClient(
            RestClient restClient,
            @Value("${bank.base-url}") String bankBaseUrl) {

        this.restClient = restClient;
        this.bankBaseUrl = bankBaseUrl;
    }

    // Safe GET: retry once if the connection fails.
    public BankTransactionResponse getTransaction(String transactionRef) {

        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                return restClient.get()
                        .uri(bankBaseUrl + "/fake-bank/transactions/{ref}",
                                transactionRef)
                        .retrieve()
                        .body(BankTransactionResponse.class);

            } catch (HttpClientErrorException.NotFound exception) {
                return null;

            } catch (ResourceAccessException exception) {

                // One retry is allowed for this GET request only.
                if (attempt == 2) {
                    throw exception;
                }
            }
        }

        return null;
    }

    // POST: intentionally no automatic retry.
    public BankTransactionResponse createTransaction(
            String transactionRef,
            String sourceAccount,
            BigDecimal amount) {

        return restClient.post()
                .uri(bankBaseUrl + "/fake-bank/fd")
                .header("X-Transaction-Ref", transactionRef)
                .body(new BankCreateRequest(sourceAccount, amount))
                .retrieve()
                .body(BankTransactionResponse.class);
    }

    public record BankCreateRequest(
            String sourceAccountNumber,
            BigDecimal amount
    ) {}
}
