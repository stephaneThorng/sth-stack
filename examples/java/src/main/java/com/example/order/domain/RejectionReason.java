package com.example.order.domain;

import org.jspecify.annotations.NullMarked;

@NullMarked
public enum RejectionReason {
    SHOP_CLOSED("shop_closed"),
    OUT_OF_STOCK("out_of_stock");

    private final String code;

    RejectionReason(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }
}
