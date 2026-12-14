package com.example.order.domain;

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
