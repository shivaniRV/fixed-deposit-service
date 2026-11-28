package com.eightbyte.fd_service.exception;

public class BankTimeoutException extends RuntimeException {

    public BankTimeoutException(String message, Throwable cause) {
        super(message, cause);
    }
}