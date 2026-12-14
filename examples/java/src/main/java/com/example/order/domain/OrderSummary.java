package com.example.order.domain;

import java.time.LocalDate;
import org.jspecify.annotations.NullMarked;

/** What a customer may know about one of their orders. */
@NullMarked
public record OrderSummary(OrderId id, OrderStatus status, LocalDate deliveryDate) {}
