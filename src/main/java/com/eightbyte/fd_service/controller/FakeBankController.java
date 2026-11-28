
package com.eightbyte.fd_service.controller;

import com.eightbyte.fd_service.client.BankHttpClient.BankCreateRequest;
import com.eightbyte.fd_service.dto.response.BankTransactionResponse;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/fake-bank")
public class FakeBankController {

    private final Map<String, BankTransactionResponse> transactions =
            new ConcurrentHashMap<>();

    @PostMapping("/fd")
    public ResponseEntity<BankTransactionResponse> createFD(
            @RequestHeader("X-Transaction-Ref") String transactionRef,
            @RequestBody BankCreateRequest request) {

        BigDecimal amount = request.amount();

        // Simulate insufficient funds.
        if (amount.compareTo(new BigDecimal("13")) == 0) {

            BankTransactionResponse failed =
                    new BankTransactionResponse(
                            transactionRef,
                            "FAILED",
                            "INSUFFICIENT_FUNDS",
                            amount
                    );

            return saveIfAbsent(transactionRef, failed);
        }

        // Simulate server failure without recording a transaction.
        if (amount.compareTo(new BigDecimal("500")) == 0) {
            return ResponseEntity
                    .status(HttpStatus.SERVICE_UNAVAILABLE)
                    .build();
        }

        // Simulate a slow bank response.
        if (amount.compareTo(new BigDecimal("999")) == 0) {

            BankTransactionResponse success =
                    new BankTransactionResponse(
                            transactionRef,
                            "SUCCESS",
                            "Fixed deposit created successfully",
                            amount
                    );

            ResponseEntity<BankTransactionResponse> response =
                    saveIfAbsent(transactionRef, success);

            if (response.getStatusCode().value() == HttpStatus.CONFLICT.value()) {
                return response;
            }

            try {
                Thread.sleep(5000);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }

            return response;
        }

        BankTransactionResponse success =
                new BankTransactionResponse(
                        transactionRef,
                        "SUCCESS",
                        "Fixed deposit created successfully",
                        amount
                );

        return saveIfAbsent(transactionRef, success);
    }

    private ResponseEntity<BankTransactionResponse> saveIfAbsent(
            String transactionRef,
            BankTransactionResponse transaction) {

        BankTransactionResponse existing =
                transactions.putIfAbsent(transactionRef, transaction);

        if (existing != null) {
            return ResponseEntity
                    .status(HttpStatus.CONFLICT)
                    .body(existing);
        }

        return ResponseEntity.ok(transaction);
    }

    @GetMapping("/transactions/{transactionRef}")
    public ResponseEntity<BankTransactionResponse> getTransaction(
            @PathVariable String transactionRef) {

        BankTransactionResponse transaction =
                transactions.get(transactionRef);

        if (transaction == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok(transaction);
    }
}
