package com.example.order.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class OrderPolicyTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);
    private static final ProductId KEYBOARD = new ProductId("keyboard");

    private final OrderPolicy policy =
            new OrderPolicy(Clock.fixed(MONDAY.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC));

    @Test
    void shouldAcceptAnOrderWhenEveryProductIsInStock() {
        StockSnapshot stock = StockSnapshot.openWith(Map.of(KEYBOARD, 3));

        OrderDecision decision = policy.evaluate(List.of(new OrderLine(KEYBOARD, 3)), stock);

        assertEquals(new OrderDecision.Accepted(MONDAY, MONDAY.plusDays(2)), decision);
    }

    @Test
    void shouldRejectAnOrderWhenAProductIsOutOfStock() {
        StockSnapshot stock = StockSnapshot.openWith(Map.of(KEYBOARD, 0));

        OrderDecision decision = policy.evaluate(List.of(new OrderLine(KEYBOARD, 1)), stock);

        assertEquals(new OrderDecision.Rejected(RejectionReason.OUT_OF_STOCK), decision);
    }

    @Test
    void shouldRejectAnOrderWhenTheShopIsClosedToday() {
        StockSnapshot stock = new StockSnapshot(Map.of(KEYBOARD, 3), Set.of(MONDAY));

        OrderDecision decision = policy.evaluate(List.of(new OrderLine(KEYBOARD, 1)), stock);

        assertEquals(new OrderDecision.Rejected(RejectionReason.SHOP_CLOSED), decision);
    }
}
