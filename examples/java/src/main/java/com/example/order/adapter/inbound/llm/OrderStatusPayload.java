package com.example.order.adapter.inbound.llm;

import com.example.order.application.model.OrderSummary;
import org.jspecify.annotations.NullMarked;

/** What the model reads: owned by the adapter, never a domain object. Each case has its own JSON shape (LLMS-004). */
@NullMarked
public sealed interface OrderStatusPayload {

    record Found(String orderNumber, String status, String deliveryDate) implements OrderStatusPayload {
        static Found from(OrderSummary order) {
            return new Found(order.id().value().toString(), order.status().code(), order.deliveryDate().toString());
        }
    }

    record NotFound(String unknownOrderNumber) implements OrderStatusPayload {}

    record InvalidOrderNumber(String invalidOrderNumber) implements OrderStatusPayload {}
}
