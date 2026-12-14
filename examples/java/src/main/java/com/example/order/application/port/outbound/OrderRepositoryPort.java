package com.example.order.application.port.outbound;

import com.example.order.domain.CustomerId;
import com.example.order.domain.IdempotencyKey;
import com.example.order.application.model.NewOrder;
import com.example.order.domain.OrderId;
import com.example.order.domain.OrderLine;
import com.example.order.application.model.OrderSummary;
import com.example.order.domain.StockSnapshot;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.NullMarked;

/** Order storage. Holds no business rule: decisions belong to OrderPolicy. */
@NullMarked
public interface OrderRepositoryPort {

    Optional<OrderId> findByIdempotencyKey(CustomerId customerId, IdempotencyKey key);

    /** Locks the stock of these products until the current transaction ends, then reads it with the closed days. */
    StockSnapshot lockStock(List<OrderLine> lines);

    /** Stores the order and its lines, and takes their quantities out of the stock. */
    void insert(NewOrder order);

    Optional<OrderSummary> find(CustomerId customerId, OrderId orderId);
}
