package com.example.order.adapter.outbound.persistence;

import com.example.order.adapter.outbound.persistence.OrderSchema.ClosedDays;
import com.example.order.adapter.outbound.persistence.OrderSchema.OrderLines;
import com.example.order.adapter.outbound.persistence.OrderSchema.Orders;
import com.example.order.adapter.outbound.persistence.OrderSchema.Stock;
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
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jooq.DSLContext;
import org.jspecify.annotations.NullMarked;

/** Stores and loads; decides nothing. Joins the transaction opened by JooqTransactionAdapter on the same DSLContext. */
@NullMarked
public final class SqlOrderRepository implements OrderRepositoryPort {

    private final DSLContext dsl;

    public SqlOrderRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Optional<OrderId> findByIdempotencyKey(CustomerId customerId, IdempotencyKey key) {
        return dsl.select(Orders.ID)
                .from(Orders.TABLE)
                .where(Orders.CUSTOMER_ID.eq(customerId.value()))
                .and(Orders.IDEMPOTENCY_KEY.eq(key.value()))   // unique (customer_id, idempotency_key)
                .fetchOptional(record -> new OrderId(record.get(Orders.ID)));
    }

    @Override
    public StockSnapshot lockStock(List<OrderLine> lines) {
        List<String> productIds = lines.stream().map(line -> line.productId().value()).toList();
        Map<ProductId, Integer> quantities = dsl.select(Stock.PRODUCT_ID, Stock.QUANTITY)
                .from(Stock.TABLE)
                .where(Stock.PRODUCT_ID.in(productIds))
                .orderBy(Stock.PRODUCT_ID)   // every transaction locks in the same order: no deadlock
                .forUpdate()
                .fetchMap(record -> new ProductId(record.get(Stock.PRODUCT_ID)), record -> record.get(Stock.QUANTITY));
        Set<LocalDate> closedDays = dsl.select(ClosedDays.DAY).from(ClosedDays.TABLE).fetchSet(ClosedDays.DAY);
        return new StockSnapshot(quantities, closedDays);
    }

    @Override
    public void insert(NewOrder order) {
        dsl.insertInto(Orders.TABLE)
                .set(Orders.ID, order.id().value())
                .set(Orders.CUSTOMER_ID, order.customerId().value())
                .set(Orders.IDEMPOTENCY_KEY, order.idempotencyKey().value())
                .set(Orders.STATUS, OrderStatus.PLACED.code())
                .set(Orders.ORDER_DATE, order.orderDate())
                .set(Orders.DELIVERY_DATE, order.deliveryDate())
                .execute();
        order.lines().forEach(line -> {
            dsl.insertInto(OrderLines.TABLE)
                    .set(OrderLines.ORDER_ID, order.id().value())
                    .set(OrderLines.PRODUCT_ID, line.productId().value())
                    .set(OrderLines.QUANTITY, line.quantity())
                    .execute();
            dsl.update(Stock.TABLE)
                    .set(Stock.QUANTITY, Stock.QUANTITY.minus(line.quantity()))
                    .where(Stock.PRODUCT_ID.eq(line.productId().value()))
                    .execute();
        });
    }

    @Override
    public Optional<OrderSummary> find(CustomerId customerId, OrderId orderId) {
        return dsl.select(Orders.STATUS, Orders.DELIVERY_DATE)
                .from(Orders.TABLE)
                .where(Orders.ID.eq(orderId.value()))
                .and(Orders.CUSTOMER_ID.eq(customerId.value()))
                .fetchOptional(record -> new OrderSummary(
                        orderId, OrderStatus.fromCode(record.get(Orders.STATUS)), record.get(Orders.DELIVERY_DATE)));
    }
}
