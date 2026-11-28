package com.eightbyte.fd_service.dto.response;

public record DepositResponse(
        String transactionRef,
        String status,
        String message,
        String maskedSourceAccount
) {}