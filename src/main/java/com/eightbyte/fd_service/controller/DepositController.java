
package com.eightbyte.fd_service.controller;

import com.eightbyte.fd_service.dto.request.CreateDepositRequest;
import com.eightbyte.fd_service.dto.response.DepositResponse;
import com.eightbyte.fd_service.service.DepositService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

@RestController
@Validated
@RequestMapping("/v1/deposits")
public class DepositController {

    private final DepositService depositService;

    public DepositController(DepositService depositService) {
        this.depositService = depositService;
    }

    @PostMapping
    public ResponseEntity<DepositResponse> createDeposit(
            @RequestHeader("X-Client-Id")
            @NotBlank(message = "Client ID is required")
            String clientId,

            @RequestHeader("Idempotency-Key")
            @NotBlank(message = "Idempotency key is required")
            String idempotencyKey,

            @Valid @RequestBody CreateDepositRequest request) {

        DepositResponse response = depositService.createDeposit(
                clientId,
                idempotencyKey,
                request
        );

        if ("PENDING".equals(response.status())) {
            return ResponseEntity.accepted().body(response);
        }

        return ResponseEntity.ok(response);
    }

    @GetMapping("/{transactionRef}")
    public ResponseEntity<DepositResponse> getDeposit(
            @PathVariable String transactionRef) {

        DepositResponse response =
                depositService.getDeposit(transactionRef);

        if ("NOT_FOUND".equals(response.status())) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(response);
        }

        return ResponseEntity.ok(response);
    }
}
