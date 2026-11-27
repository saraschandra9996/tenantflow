package com.tenantflow.common.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

/**
 * Idempotency keys: clients send {@code Idempotency-Key} on POSTs; if it is
 * absent the server derives a deterministic key from the request payload
 * hash. Consumers (notification / usage) deduplicate on this key so a
 * Kafka redelivery never double-counts or double-notifies.
 */
public final class IdempotencyUtil {

    private IdempotencyUtil() {
    }

    public static String newKey() {
        return UUID.randomUUID().toString();
    }

    public static String hash(String... parts) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (String part : parts) {
                if (part != null) {
                    digest.update(part.getBytes(StandardCharsets.UTF_8));
                    digest.update((byte) 0);
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static String orGenerate(String suppliedKey, String... payloadParts) {
        return (suppliedKey != null && !suppliedKey.isBlank()) ? suppliedKey.trim() : hash(payloadParts);
    }
}
