package com.example.order.application.model;

import com.example.order.domain.CustomerId;
import com.example.order.domain.IdempotencyKey;
import com.example.order.domain.OrderId;
import com.example.order.domain.OrderLine;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.NullMarked;

/** An order the policy accepted, ready to be stored. */
@NullMarked
public record NewOrder(
        OrderId id,
        CustomerId customerId,
        IdempotencyKey idempotencyKey,
        List<OrderLine> lines,
        LocalDate orderDate,
        LocalDate deliveryDate) {

    public NewOrder {
        lines = List.copyOf(lines);
    }
}
