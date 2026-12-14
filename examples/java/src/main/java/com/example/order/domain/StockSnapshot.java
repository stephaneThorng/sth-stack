package com.example.order.domain;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.NullMarked;

/** What the policy needs to know about the shop at the time of an order. */
@NullMarked
public record StockSnapshot(Map<ProductId, Integer> availableQuantities, Set<LocalDate> closedDays) {

    public StockSnapshot {
        availableQuantities = Map.copyOf(availableQuantities);
        closedDays = Set.copyOf(closedDays);
    }

    public static StockSnapshot openWith(Map<ProductId, Integer> availableQuantities) {
        return new StockSnapshot(availableQuantities, Set.of());
    }

    public boolean isClosedOn(LocalDate day) {
        return closedDays.contains(day);
    }

    public boolean hasAtLeast(ProductId productId, int quantity) {
        return availableQuantities.getOrDefault(productId, 0) >= quantity;
    }
}
