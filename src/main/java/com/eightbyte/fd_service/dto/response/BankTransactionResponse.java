package com.eightbyte.fd_service.dto.response;

import java.math.BigDecimal;

public record BankTransactionResponse(
        String transactionRef,
        String status,
        String message,
        BigDecimal amount
) {}