package com.eightbyte.fd_service.util;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
public class TransactionReferenceGenerator {

    public String generate(String clientId, String idempotencyKey) {

        String input = clientId + ":" + idempotencyKey;

        UUID uuid = UUID.nameUUIDFromBytes(
                input.getBytes(StandardCharsets.UTF_8)
        );

        String hash = uuid.toString()
                .replace("-", "")
                .substring(0, 18);

        return "FD" + hash;
    }
}