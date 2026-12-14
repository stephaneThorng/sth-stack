create table stock (
    product_id varchar(64) primary key,
    quantity   integer     not null check (quantity >= 0)
);

create table closed_days (
    day date primary key
);

create table orders (
    id              uuid        primary key,
    customer_id     uuid        not null,
    idempotency_key varchar(64) not null,
    status          varchar(16) not null,
    order_date      date        not null,
    delivery_date   date        not null,
    unique (customer_id, idempotency_key)
);

create table order_lines (
    order_id   uuid        not null references orders (id),
    product_id varchar(64) not null references stock (product_id),
    quantity   integer     not null check (quantity > 0),
    primary key (order_id, product_id)
);
