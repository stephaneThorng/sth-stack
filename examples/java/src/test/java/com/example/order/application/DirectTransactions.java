package com.example.order.application;

import com.example.order.application.port.outbound.TransactionPort;
import java.util.function.Supplier;

/** Hand-written fake: runs the work directly, as a single-threaded test needs no isolation. */
final class DirectTransactions implements TransactionPort {

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        return work.get();
    }
}
