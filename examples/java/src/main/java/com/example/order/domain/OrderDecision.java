package com.example.order.domain;

import java.time.LocalDate;
import org.jspecify.annotations.NullMarked;

@NullMarked
public sealed interface OrderDecision {

    record Accepted(LocalDate orderDate, LocalDate deliveryDate) implements OrderDecision {}

    record Rejected(RejectionReason reason) implements OrderDecision {}
}
