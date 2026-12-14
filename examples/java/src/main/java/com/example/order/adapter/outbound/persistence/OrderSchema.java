package com.example.order.adapter.outbound.persistence;

import java.time.LocalDate;
import java.util.UUID;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jooq.impl.SQLDataType;
import org.jspecify.annotations.NullMarked;

/** Tables and columns. In a repository, jOOQ generates them from the schema; here they are written by hand. */
@NullMarked
final class OrderSchema {

    private OrderSchema() {}

    static final class Orders {
        static final Table<Record> TABLE = DSL.table(DSL.name("orders"));
        static final Field<UUID> ID = DSL.field(DSL.name("orders", "id"), SQLDataType.UUID);
        static final Field<UUID> CUSTOMER_ID = DSL.field(DSL.name("orders", "customer_id"), SQLDataType.UUID);
        static final Field<String> IDEMPOTENCY_KEY =
                DSL.field(DSL.name("orders", "idempotency_key"), SQLDataType.VARCHAR);
        static final Field<String> STATUS = DSL.field(DSL.name("orders", "status"), SQLDataType.VARCHAR);
        static final Field<LocalDate> ORDER_DATE = DSL.field(DSL.name("orders", "order_date"), SQLDataType.LOCALDATE);
        static final Field<LocalDate> DELIVERY_DATE =
                DSL.field(DSL.name("orders", "delivery_date"), SQLDataType.LOCALDATE);

        private Orders() {}
    }

    static final class OrderLines {
        static final Table<Record> TABLE = DSL.table(DSL.name("order_lines"));
        static final Field<UUID> ORDER_ID = DSL.field(DSL.name("order_lines", "order_id"), SQLDataType.UUID);
        static final Field<String> PRODUCT_ID = DSL.field(DSL.name("order_lines", "product_id"), SQLDataType.VARCHAR);
        static final Field<Integer> QUANTITY = DSL.field(DSL.name("order_lines", "quantity"), SQLDataType.INTEGER);

        private OrderLines() {}
    }

    static final class Stock {
        static final Table<Record> TABLE = DSL.table(DSL.name("stock"));
        static final Field<String> PRODUCT_ID = DSL.field(DSL.name("stock", "product_id"), SQLDataType.VARCHAR);
        static final Field<Integer> QUANTITY = DSL.field(DSL.name("stock", "quantity"), SQLDataType.INTEGER);

        private Stock() {}
    }

    static final class ClosedDays {
        static final Table<Record> TABLE = DSL.table(DSL.name("closed_days"));
        static final Field<LocalDate> DAY = DSL.field(DSL.name("closed_days", "day"), SQLDataType.LOCALDATE);

        private ClosedDays() {}
    }
}
