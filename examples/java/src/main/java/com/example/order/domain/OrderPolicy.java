package com.example.order.domain;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.jspecify.annotations.NullMarked;

/** Decides whether an order can be placed. Pure: everything it needs comes in, today included (ARCH-005). */
@NullMarked
public final class OrderPolicy {

    private static final int DELIVERY_DAYS = 2;

    private final Clock clock;

    /** @param clock carries the shop's time zone, which defines "today" (PRAC-003) */
    public OrderPolicy(Clock clock) {
        this.clock = clock;
    }

    public OrderDecision evaluate(List<OrderLine> lines, StockSnapshot stock) {
        LocalDate today = LocalDate.now(clock);
        if (stock.isClosedOn(today)) {
            return new OrderDecision.Rejected(RejectionReason.SHOP_CLOSED);
        }
        boolean isFullyInStock = lines.stream().allMatch(line -> stock.hasAtLeast(line.productId(), line.quantity()));
        return isFullyInStock
                ? new OrderDecision.Accepted(today, today.plusDays(DELIVERY_DAYS))
                : new OrderDecision.Rejected(RejectionReason.OUT_OF_STOCK);
    }
}
