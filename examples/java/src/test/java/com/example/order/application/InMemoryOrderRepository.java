package com.example.order.application;

import com.example.order.application.port.outbound.OrderRepositoryPort;
import com.example.order.domain.CustomerId;
import com.example.order.domain.IdempotencyKey;
import com.example.order.application.model.NewOrder;
import com.example.order.domain.OrderId;
import com.example.order.domain.OrderLine;
import com.example.order.domain.OrderStatus;
import com.example.order.application.model.OrderSummary;
import com.example.order.domain.ProductId;
import com.example.order.domain.StockSnapshot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Hand-written fake: the second implementation of the port (PRAC-010), honouring its documented contract. */
final class InMemoryOrderRepository implements OrderRepositoryPort {

    private final Map<ProductId, Integer> stock;
    private final List<NewOrder> orders = new ArrayList<>();

    InMemoryOrderRepository(Map<ProductId, Integer> stock) {
        this.stock = new HashMap<>(stock);
    }

    @Override
    public Optional<OrderId> findByIdempotencyKey(CustomerId customerId, IdempotencyKey key) {
        return orders.stream()
                .filter(order -> order.customerId().equals(customerId) && order.idempotencyKey().equals(key))
                .map(NewOrder::id)
                .findFirst();
    }

    @Override
    public StockSnapshot lockStock(List<OrderLine> lines) {
        return StockSnapshot.openWith(stock);
    }

    @Override
    public void insert(NewOrder order) {
        orders.add(order);
        order.lines().forEach(line -> stock.merge(line.productId(), -line.quantity(), Integer::sum));
    }

    @Override
    public Optional<OrderSummary> find(CustomerId customerId, OrderId orderId) {
        return orders.stream()
                .filter(order -> order.customerId().equals(customerId) && order.id().equals(orderId))
                .map(order -> new OrderSummary(order.id(), OrderStatus.PLACED, order.deliveryDate()))
                .findFirst();
    }

    int count() {
        return orders.size();
    }

    int stockOf(ProductId productId) {
        return stock.getOrDefault(productId, 0);
    }
}
