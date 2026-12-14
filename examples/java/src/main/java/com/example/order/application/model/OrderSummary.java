package com.example.order.application.model;

import com.example.order.domain.OrderId;
import com.example.order.domain.OrderStatus;
import java.time.LocalDate;
import org.jspecify.annotations.NullMarked;

/** What a customer may know about one of their orders. */
@NullMarked
public record OrderSummary(OrderId id, OrderStatus status, LocalDate deliveryDate) {}
