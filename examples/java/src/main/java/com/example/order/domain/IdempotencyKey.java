package com.example.order.domain;

import org.jspecify.annotations.NullMarked;

/** Chosen by the client; the same key sent twice by the same customer means the same order (PRAC-016). */
@NullMarked
public record IdempotencyKey(String value) {

    private static final int MAX_LENGTH = 64;

    public IdempotencyKey {
        if (value.isBlank() || value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("an idempotency key has 1 to " + MAX_LENGTH + " characters");
        }
    }

    public static IdempotencyKey parse(String raw) {
        return new IdempotencyKey(raw.trim());
    }
}
