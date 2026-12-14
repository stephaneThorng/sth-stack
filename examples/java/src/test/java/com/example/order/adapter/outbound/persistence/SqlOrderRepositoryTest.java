package com.example.order.adapter.outbound.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.order.application.OrderService;
import com.example.order.application.usecase.OrderUseCase.PlaceOrderCommand;
import com.example.order.application.usecase.OrderUseCase.PlaceOrderResult;
import com.example.order.domain.CustomerId;
import com.example.order.domain.IdempotencyKey;
import com.example.order.application.model.NewOrder;
import com.example.order.domain.OrderId;
import com.example.order.domain.OrderLine;
import com.example.order.domain.OrderPolicy;
import com.example.order.domain.OrderStatus;
import com.example.order.application.model.OrderSummary;
import com.example.order.domain.ProductId;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.impl.DSL;
import org.jooq.impl.DataSourceConnectionProvider;
import org.jooq.impl.DefaultConfiguration;
import org.jooq.impl.ThreadLocalTransactionProvider;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/** Against a real PostgreSQL (TEST-002); fails, rather than skips, when Docker is missing (TEST-007). */
@Testcontainers
class SqlOrderRepositoryTest {

    @Container
    private static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17-alpine");

    private static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);
    private static final ProductId KEYBOARD = new ProductId("keyboard");
    private static final CustomerId ALICE = new CustomerId(UUID.fromString("00000000-0000-0000-0000-00000000000a"));
    private static final CustomerId BOB = new CustomerId(UUID.fromString("00000000-0000-0000-0000-00000000000b"));

    private static DSLContext dsl;
    private SqlOrderRepository repository;

    @BeforeAll
    static void createSchema() throws Exception {
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        dsl = DSL.using(new DefaultConfiguration()
                .set(SQLDialect.POSTGRES)
                .set(new ThreadLocalTransactionProvider(new DataSourceConnectionProvider(dataSource))));
        try (var schema = SqlOrderRepositoryTest.class.getResourceAsStream("/schema.sql")) {
            dsl.execute(new String(Objects.requireNonNull(schema).readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    @BeforeEach
    void resetData() {
        dsl.execute("truncate order_lines, orders, stock, closed_days");
        dsl.execute("insert into stock (product_id, quantity) values ('keyboard', 5)");
        repository = new SqlOrderRepository(dsl);
    }

    @Test
    void shouldFindAStoredOrderOnlyForItsCustomer() {
        OrderId orderId = OrderId.newId();
        repository.insert(newOrder(orderId, ALICE, "k-1", 2));

        assertEquals(Optional.of(new OrderSummary(orderId, OrderStatus.PLACED, MONDAY.plusDays(2))),
                repository.find(ALICE, orderId));
        assertTrue(repository.find(BOB, orderId).isEmpty());
    }

    @Test
    void shouldFindAnIdempotencyKeyOnlyForItsCustomer() {
        OrderId orderId = OrderId.newId();
        repository.insert(newOrder(orderId, ALICE, "k-1", 1));

        assertEquals(Optional.of(orderId), repository.findByIdempotencyKey(ALICE, IdempotencyKey.parse("k-1")));
        assertTrue(repository.findByIdempotencyKey(BOB, IdempotencyKey.parse("k-1")).isEmpty());
    }

    @Test
    void shouldTakeTheOrderedQuantitiesOutOfTheStock() {
        repository.insert(newOrder(OrderId.newId(), ALICE, "k-1", 2));

        boolean hasThreeLeft = dsl.transactionResult(() -> repository.lockStock(List.of(new OrderLine(KEYBOARD, 1)))
                .hasAtLeast(KEYBOARD, 3));

        assertTrue(hasThreeLeft);
    }

    /** TEST-004: the idempotency check runs after the stock lock, so two simultaneous replays place one order. */
    @Test
    void shouldPlaceOneOrderWhenTheSameCommandArrivesTwiceAtOnce() throws Exception {
        OrderService service = new OrderService(repository, new JooqTransactionAdapter(dsl),
                new OrderPolicy(Clock.fixed(MONDAY.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)));
        PlaceOrderCommand command = new PlaceOrderCommand(ALICE, IdempotencyKey.parse("k-1"),
                List.of(new OrderLine(KEYBOARD, 1)));
        CountDownLatch start = new CountDownLatch(1);
        Callable<PlaceOrderResult> placeOrder = () -> {
            start.await();
            return service.placeOrder(command);
        };

        try (ExecutorService threads = Executors.newFixedThreadPool(2)) {
            Future<PlaceOrderResult> first = threads.submit(placeOrder);
            Future<PlaceOrderResult> second = threads.submit(placeOrder);
            start.countDown();
            List<PlaceOrderResult> results = List.of(first.get(), second.get());

            assertEquals(1, results.stream().filter(PlaceOrderResult.Placed.class::isInstance).count());
            assertEquals(1, results.stream().filter(PlaceOrderResult.AlreadyPlaced.class::isInstance).count());
        }
        assertEquals(1, dsl.fetchCount(DSL.table("orders")));
    }

    private static NewOrder newOrder(OrderId orderId, CustomerId customer, String key, int quantity) {
        return new NewOrder(orderId, customer, IdempotencyKey.parse(key), List.of(new OrderLine(KEYBOARD, quantity)),
                MONDAY, MONDAY.plusDays(2));
    }
}
