package com.example.order.domain;

import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record OrderId(UUID value) {

    public static OrderId newId() {
        return new OrderId(UUID.randomUUID());
    }

    /** Parses input a boundary already trusts. @throws IllegalArgumentException when the value is not a UUID */
    public static OrderId parse(String raw) {
        return new OrderId(UUID.fromString(raw.trim()));
    }

    /** Parses untrusted input (model output, free text): an invalid value is an expected outcome, not an error. */
    public static Optional<OrderId> tryParse(String raw) {
        try {
            return Optional.of(parse(raw));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }
}
