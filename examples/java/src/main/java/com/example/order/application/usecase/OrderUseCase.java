package com.example.order.application.usecase;

import com.example.order.domain.CustomerId;
import com.example.order.domain.IdempotencyKey;
import com.example.order.domain.OrderId;
import com.example.order.domain.OrderLine;
import com.example.order.application.model.OrderSummary;
import com.example.order.domain.RejectionReason;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface OrderUseCase {

    /** Idempotent per customer: replaying a command returns AlreadyPlaced with the first order's id. */
    PlaceOrderResult placeOrder(PlaceOrderCommand command);

    /** Finds an order only for the customer who placed it. */
    Optional<OrderSummary> findOrder(OrderQuery query);

    record PlaceOrderCommand(CustomerId customerId, IdempotencyKey idempotencyKey, List<OrderLine> lines) {
        public PlaceOrderCommand {
            if (lines.isEmpty()) {
                throw new IllegalArgumentException("an order needs at least one line");
            }
            if (lines.stream().map(OrderLine::productId).distinct().count() < lines.size()) {
                throw new IllegalArgumentException("an order has one line per product");
            }
            lines = List.copyOf(lines);
        }
    }

    record OrderQuery(CustomerId customerId, OrderId orderId) {}

    sealed interface PlaceOrderResult {
        record Placed(OrderId orderId) implements PlaceOrderResult {}

        record AlreadyPlaced(OrderId orderId) implements PlaceOrderResult {}

        record Rejected(RejectionReason reason) implements PlaceOrderResult {}
    }
}
