package com.example.order.adapter.inbound;

import com.example.order.application.usecase.OrderUseCase;
import com.example.order.application.model.OrderSummary;
import com.example.order.domain.RejectionReason;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

/** Hand-written fake of the use case for inbound adapter tests: answers what the test set, records what it got. */
public final class FakeOrderUseCase implements OrderUseCase {

    private PlaceOrderResult nextResult = new PlaceOrderResult.Rejected(RejectionReason.SHOP_CLOSED);
    private final Map<OrderQuery, OrderSummary> orders = new HashMap<>();
    private @Nullable PlaceOrderCommand lastCommand;

    public void answer(PlaceOrderResult result) {
        nextResult = result;
    }

    public void store(OrderQuery query, OrderSummary order) {
        orders.put(query, order);
    }

    public @Nullable PlaceOrderCommand lastCommand() {
        return lastCommand;
    }

    @Override
    public PlaceOrderResult placeOrder(PlaceOrderCommand command) {
        lastCommand = command;
        return nextResult;
    }

    @Override
    public Optional<OrderSummary> findOrder(OrderQuery query) {
        return Optional.ofNullable(orders.get(query));
    }
}
