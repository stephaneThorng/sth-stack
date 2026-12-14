package com.example.order.domain;

import java.util.Arrays;
import org.jspecify.annotations.NullMarked;

@NullMarked
public enum OrderStatus {
    PLACED("placed");

    private final String code;

    OrderStatus(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    /** Reads a stored code. @throws IllegalArgumentException for a code no status has */
    public static OrderStatus fromCode(String code) {
        return Arrays.stream(values())
                .filter(status -> status.code.equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown order status " + code));
    }
}
