package com.example.order.application.port.outbound;

import java.util.function.Supplier;
import org.jspecify.annotations.NullMarked;

@NullMarked
public interface TransactionPort {

    /** Runs the work in one transaction: every repository call inside commits or rolls back together. */
    <T> T inTransaction(Supplier<T> work);
}
