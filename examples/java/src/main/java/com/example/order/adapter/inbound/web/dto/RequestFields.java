package com.example.order.adapter.inbound.web.dto;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

@NullMarked
final class RequestFields {

    private RequestFields() {}

    /** @throws IllegalArgumentException naming the missing field, mapped to 400 by HttpErrors */
    static <T> T required(@Nullable T value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value;
    }
}
