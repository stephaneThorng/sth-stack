package com.example.order.domain;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record ProductId(String value) {

    public ProductId {
        if (value.isBlank()) {
            throw new IllegalArgumentException("a product id must not be blank");
        }
    }
}
