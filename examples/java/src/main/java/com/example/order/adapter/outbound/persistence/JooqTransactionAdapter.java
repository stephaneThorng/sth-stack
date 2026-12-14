package com.example.order.adapter.outbound.persistence;

import com.example.order.application.port.outbound.TransactionPort;
import java.util.function.Supplier;
import org.jooq.DSLContext;
import org.jspecify.annotations.NullMarked;

/** The DSLContext is built with a ThreadLocalTransactionProvider: repositories sharing it join this transaction. */
@NullMarked
public final class JooqTransactionAdapter implements TransactionPort {

    private final DSLContext dsl;

    public JooqTransactionAdapter(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public <T> T inTransaction(Supplier<T> work) {
        return dsl.transactionResult(work::get);
    }
}
