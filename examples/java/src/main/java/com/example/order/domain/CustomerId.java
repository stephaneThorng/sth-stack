package com.example.order.domain;

import java.util.UUID;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record CustomerId(UUID value) {

    /** Parses a verified identity. @throws IllegalArgumentException when the value is not a UUID */
    public static CustomerId parse(String raw) {
        return new CustomerId(UUID.fromString(raw.trim()));
    }
}
