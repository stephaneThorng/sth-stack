package com.example.order.adapter.inbound.web.dto;

import static com.example.order.adapter.inbound.web.dto.RequestFields.required;

import com.example.order.application.usecase.OrderUseCase.PlaceOrderCommand;
import com.example.order.domain.CustomerId;
import com.example.order.domain.IdempotencyKey;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;

/** Fields are nullable: the client may omit them, and toCommand rejects what is missing. */
@NullMarked
@JsonIgnoreProperties(ignoreUnknown = true)   // a forged field such as customerId is dropped, never read
public record PlaceOrderRequest(@Nullable String idempotencyKey, @Nullable List<OrderLineRequest> lines) {

    /** Parses once, at the boundary; invalid input throws IllegalArgumentException, mapped to 400. */
    public PlaceOrderCommand toCommand(CustomerId customerId) {
        return new PlaceOrderCommand(customerId, IdempotencyKey.parse(required(idempotencyKey, "idempotencyKey")),
                required(lines, "lines").stream().map(OrderLineRequest::toOrderLine).toList());
    }
}
