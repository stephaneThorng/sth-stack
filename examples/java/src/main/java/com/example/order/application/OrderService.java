package com.example.order.application;

import com.example.order.application.port.outbound.OrderRepositoryPort;
import com.example.order.application.port.outbound.TransactionPort;
import com.example.order.application.usecase.OrderUseCase;
import com.example.order.application.model.NewOrder;
import com.example.order.domain.OrderDecision;
import com.example.order.domain.OrderId;
import com.example.order.domain.OrderPolicy;
import com.example.order.application.model.OrderSummary;
import com.example.order.domain.StockSnapshot;
import java.util.Optional;
import org.jspecify.annotations.NullMarked;

/** Orchestrates the ports inside a transaction; the decision itself is the policy's. */
@NullMarked
public final class OrderService implements OrderUseCase {

    private final OrderRepositoryPort orders;
    private final TransactionPort transactions;
    private final OrderPolicy policy;

    public OrderService(OrderRepositoryPort orders, TransactionPort transactions, OrderPolicy policy) {
        this.orders = orders;
        this.transactions = transactions;
        this.policy = policy;
    }

    @Override
    public PlaceOrderResult placeOrder(PlaceOrderCommand command) {
        return transactions.inTransaction(() -> {
            // Lock first: two concurrent replays cannot both pass the idempotency check (PRAC-008).
            // The unique constraint (customer_id, idempotency_key) is the backstop.
            StockSnapshot stock = orders.lockStock(command.lines());
            return orders.findByIdempotencyKey(command.customerId(), command.idempotencyKey())
                    .<PlaceOrderResult>map(PlaceOrderResult.AlreadyPlaced::new)
                    .orElseGet(() -> place(command, stock));
        });
    }

    @Override
    public Optional<OrderSummary> findOrder(OrderQuery query) {
        return orders.find(query.customerId(), query.orderId());
    }

    private PlaceOrderResult place(PlaceOrderCommand command, StockSnapshot stock) {
        return switch (policy.evaluate(command.lines(), stock)) {
            case OrderDecision.Rejected rejected -> new PlaceOrderResult.Rejected(rejected.reason());
            case OrderDecision.Accepted accepted -> {
                OrderId orderId = OrderId.newId();
                orders.insert(new NewOrder(orderId, command.customerId(), command.idempotencyKey(), command.lines(),
                        accepted.orderDate(), accepted.deliveryDate()));
                yield new PlaceOrderResult.Placed(orderId);
            }
        };
    }
}
