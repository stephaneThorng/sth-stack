package com.example.order.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.order.application.usecase.OrderUseCase.OrderQuery;
import com.example.order.application.usecase.OrderUseCase.PlaceOrderCommand;
import com.example.order.application.usecase.OrderUseCase.PlaceOrderResult;
import com.example.order.domain.CustomerId;
import com.example.order.domain.IdempotencyKey;
import com.example.order.domain.OrderId;
import com.example.order.domain.OrderLine;
import com.example.order.domain.OrderPolicy;
import com.example.order.domain.ProductId;
import com.example.order.domain.RejectionReason;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrderServiceTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);
    private static final ProductId KEYBOARD = new ProductId("keyboard");
    private static final CustomerId ALICE = new CustomerId(UUID.fromString("00000000-0000-0000-0000-00000000000a"));
    private static final CustomerId BOB = new CustomerId(UUID.fromString("00000000-0000-0000-0000-00000000000b"));

    private final InMemoryOrderRepository orders = new InMemoryOrderRepository(Map.of(KEYBOARD, 5));
    private final OrderService service = new OrderService(orders, new DirectTransactions(),
            new OrderPolicy(Clock.fixed(MONDAY.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC)));

    @Test
    void shouldPlaceAnOrderAndTakeItsQuantityOutOfTheStock() {
        PlaceOrderResult result = service.placeOrder(command(ALICE, "k-1", 2));

        assertInstanceOf(PlaceOrderResult.Placed.class, result);
        assertEquals(3, orders.stockOf(KEYBOARD));
    }

    @Test
    void shouldReturnTheSameOrderWhenTheCommandIsReplayed() {
        PlaceOrderCommand command = command(ALICE, "k-1", 1);

        PlaceOrderResult first = service.placeOrder(command);
        PlaceOrderResult replay = service.placeOrder(command);

        OrderId placedId = assertInstanceOf(PlaceOrderResult.Placed.class, first).orderId();
        assertEquals(new PlaceOrderResult.AlreadyPlaced(placedId), replay);
        assertEquals(1, orders.count());
    }

    @Test
    void shouldPlaceASecondOrderWhenAnotherCustomerUsesTheSameKey() {
        PlaceOrderResult alice = service.placeOrder(command(ALICE, "k-1", 1));
        PlaceOrderResult bob = service.placeOrder(command(BOB, "k-1", 1));

        assertInstanceOf(PlaceOrderResult.Placed.class, bob);
        assertNotEquals(alice, bob);
        assertEquals(2, orders.count());
    }

    @Test
    void shouldRejectAnOrderAboveTheStockWithoutStoringIt() {
        PlaceOrderResult result = service.placeOrder(command(ALICE, "k-1", 6));

        assertEquals(new PlaceOrderResult.Rejected(RejectionReason.OUT_OF_STOCK), result);
        assertEquals(0, orders.count());
    }

    @Test
    void shouldFindAnOrderOnlyForTheCustomerWhoPlacedIt() {
        OrderId orderId = assertInstanceOf(PlaceOrderResult.Placed.class, service.placeOrder(command(ALICE, "k-1", 1)))
                .orderId();

        assertTrue(service.findOrder(new OrderQuery(ALICE, orderId)).isPresent());
        assertTrue(service.findOrder(new OrderQuery(BOB, orderId)).isEmpty());
    }

    private static PlaceOrderCommand command(CustomerId customer, String key, int quantity) {
        return new PlaceOrderCommand(customer, IdempotencyKey.parse(key), List.of(new OrderLine(KEYBOARD, quantity)));
    }
}
