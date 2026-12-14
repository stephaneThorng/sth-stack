package com.example.order.adapter.inbound.web.dto;

import com.example.order.domain.OrderId;
import org.jspecify.annotations.NullMarked;

@NullMarked
public record PlaceOrderResponse(String orderId) {

    public static PlaceOrderResponse of(OrderId orderId) {
        return new PlaceOrderResponse(orderId.value().toString());
    }
}
