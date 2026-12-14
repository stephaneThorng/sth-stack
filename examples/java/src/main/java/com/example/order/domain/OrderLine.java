package com.example.order.domain;

import org.jspecify.annotations.NullMarked;

@NullMarked
public record OrderLine(ProductId productId, int quantity) {

    public OrderLine {
        if (quantity < 1) {
            throw new IllegalArgumentException("a quantity is at least 1");
        }
    }
}
