# Java examples

One small, complete example per building block of the hexagon, on a neutral domain (customers placing orders).
Imitate the structure, the names and the tests; replace the domain. Where a library is unavoidable, the example is
illustrated with jOOQ (SQL), Javalin (HTTP) and LangChain4j (LLM tools): keep the shape, use the repository's own
libraries. Imports and `package` lines are omitted; every class is `@NullMarked` (JAVA-001).

## EX-01 — Identifier value object
Rules: CONS-006, PRAC-015, JAVA-003.

```java
@NullMarked
public record OrderId(UUID value) {

    public static OrderId newId() {
        return new OrderId(UUID.randomUUID());
    }

    /** Parses trusted input (a request already validated by the boundary). @throws IllegalArgumentException */
    public static OrderId parse(String raw) {
        return new OrderId(UUID.fromString(raw.trim()));
    }

    /** Parses untrusted input (model output, free text): an invalid value is an expected outcome. */
    public static Optional<OrderId> tryParse(String raw) {
        try {
            return Optional.of(parse(raw));
        } catch (IllegalArgumentException invalid) {
            return Optional.empty();
        }
    }
}
```

## EX-02 — Use case interface with its command, query and results
Rules: ARCH-001, CONS-001, CONS-002, CONS-007, PRAC-012, PRAC-016, JAVA-002, JAVA-003, JAVA-004.

```java
@NullMarked
public interface OrderUseCase {

    /** Idempotent per customer: replaying a command returns AlreadyPlaced with the first order's id. */
    PlaceOrderResult placeOrder(PlaceOrderCommand command);

    Optional<OrderSummary> findOrder(OrderQuery query);

    record PlaceOrderCommand(CustomerId customerId, IdempotencyKey idempotencyKey, List<OrderLine> lines) {
        public PlaceOrderCommand {
            if (lines.isEmpty()) {
                throw new IllegalArgumentException("an order needs at least one line");
            }
            lines = List.copyOf(lines);
        }
    }

    record OrderQuery(CustomerId customerId, OrderId orderId) {}

    sealed interface PlaceOrderResult {
        record Placed(OrderId orderId) implements PlaceOrderResult {}
        record AlreadyPlaced(OrderId orderId) implements PlaceOrderResult {}
        record Rejected(RejectionReason reason) implements PlaceOrderResult {}
    }
}
```

## EX-03 — Domain policy: a pure rule with an injected clock
Rules: ARCH-002, ARCH-005, CONS-001, PRAC-003, PRAC-011, PRAC-013, JAVA-005, JAVA-009.

```java
@NullMarked
public final class OrderPolicy {

    private final Clock clock;

    public OrderPolicy(Clock clock) {
        this.clock = clock;
    }

    public OrderDecision evaluate(List<OrderLine> lines, StockSnapshot stock) {
        LocalDate today = LocalDate.now(clock);
        if (stock.isClosedOn(today)) {
            return new OrderDecision.Rejected(RejectionReason.SHOP_CLOSED);
        }
        boolean isFullyInStock = lines.stream()
                .allMatch(line -> stock.hasAtLeast(line.productId(), line.quantity()));
        return isFullyInStock
                ? new OrderDecision.Accepted(today)
                : new OrderDecision.Rejected(RejectionReason.OUT_OF_STOCK);
    }
}

@NullMarked
public sealed interface OrderDecision {
    record Accepted(LocalDate orderDate) implements OrderDecision {}
    record Rejected(RejectionReason reason) implements OrderDecision {}
}
```

## EX-04 — Service: orchestrates ports inside a transaction, decides nothing
Rules: ARCH-005, ARCH-006, CONS-001, PRAC-008, PRAC-016, JAVA-004, JAVA-008.

```java
@NullMarked
public final class OrderService implements OrderUseCase {

    private final OrderRepositoryPort orders;
    private final TransactionPort transactions;
    private final OrderPolicy policy;

    public OrderService(OrderRepositoryPort orders, TransactionPort transactions, OrderPolicy policy) {
        this.orders = orders;
        this.transactions = transactions;
        this.policy = policy;
    }

    @Override
    public PlaceOrderResult placeOrder(PlaceOrderCommand command) {
        return transactions.inTransaction(() -> {
            // Lock first: two concurrent replays cannot both pass the idempotency check (PRAC-008).
            // The unique constraint (customer_id, idempotency_key) is the backstop.
            StockSnapshot stock = orders.lockStock(command.lines());
            return orders.findByIdempotencyKey(command.customerId(), command.idempotencyKey())
                    .<PlaceOrderResult>map(PlaceOrderResult.AlreadyPlaced::new)
                    .orElseGet(() -> place(command, stock));
        });
    }

    @Override
    public Optional<OrderSummary> findOrder(OrderQuery query) {
        return orders.find(query.customerId(), query.orderId());
    }

    private PlaceOrderResult place(PlaceOrderCommand command, StockSnapshot stock) {
        return switch (policy.evaluate(command.lines(), stock)) {
            case OrderDecision.Rejected rejected -> new PlaceOrderResult.Rejected(rejected.reason());
            case OrderDecision.Accepted accepted -> {
                OrderId orderId = OrderId.newId();
                orders.insert(new NewOrder(orderId, command.customerId(), command.idempotencyKey(),
                        command.lines(), accepted.orderDate()));
                yield new PlaceOrderResult.Placed(orderId);
            }
        };
    }
}
```

## EX-05 — Outbound port and its repository adapter (illustrated with jOOQ)
Rules: ARCH-004, ARCH-005, CONS-001, CONS-002, CONS-006, PRAC-014 (the port documents its contract).

```java
/** Order storage. Holds no business rule: decisions belong to OrderPolicy. */
@NullMarked
public interface OrderRepositoryPort {

    Optional<OrderId> findByIdempotencyKey(CustomerId customerId, IdempotencyKey key);

    /** Locks the stock rows of these products until the current transaction ends. */
    StockSnapshot lockStock(List<OrderLine> lines);

    void insert(NewOrder order);

    Optional<OrderSummary> find(CustomerId customerId, OrderId orderId);
}

@NullMarked
public final class SqlOrderRepository implements OrderRepositoryPort {

    private final DSLContext dsl;

    public SqlOrderRepository(DSLContext dsl) {
        this.dsl = dsl;
    }

    @Override
    public Optional<OrderId> findByIdempotencyKey(CustomerId customerId, IdempotencyKey key) {
        return dsl.select(ORDERS.ID)
                .from(ORDERS)
                .where(ORDERS.CUSTOMER_ID.eq(customerId.value()))
                .and(ORDERS.IDEMPOTENCY_KEY.eq(key.value()))   // unique (customer_id, idempotency_key)
                .fetchOptional(record -> new OrderId(record.get(ORDERS.ID)));
    }

    // lockStock: SELECT ... FOR UPDATE, mapped to a StockSnapshot; insert and find: plain mapping, no decision.
}
```

## EX-06 — Inbound HTTP adapter: DTOs, parsing at the boundary, one result mapping (illustrated with Javalin)
Rules: ARCH-003, ARCH-007, CONS-002, CONS-007, PRAC-004, PRAC-006, PRAC-015, JAVA-004.

```java
@NullMarked
public final class PlaceOrderController {

    private final OrderUseCase orders;

    public PlaceOrderController(OrderUseCase orders) {
        this.orders = orders;
    }

    public void register(RoutesConfig routes) {
        routes.post("/api/v1/orders", this::placeOrder);
    }

    private void placeOrder(Context ctx) {
        CustomerId customerId = AuthenticatedCustomer.require(ctx);   // set by the auth filter, never from the body
        PlaceOrderCommand command = ctx.bodyAsClass(PlaceOrderRequest.class).toCommand(customerId);
        switch (orders.placeOrder(command)) {
            case PlaceOrderResult.Placed placed ->
                    ctx.status(HttpStatus.CREATED).json(PlaceOrderResponse.of(placed.orderId()));
            case PlaceOrderResult.AlreadyPlaced already ->
                    ctx.status(HttpStatus.OK).json(PlaceOrderResponse.of(already.orderId()));
            case PlaceOrderResult.Rejected rejected ->
                    ctx.status(HttpStatus.UNPROCESSABLE_CONTENT).json(new ErrorResponse(rejected.reason().code()));
        }
    }
}

@NullMarked
public record PlaceOrderRequest(String idempotencyKey, List<OrderLineRequest> lines) {

    /** Parses once; invalid input throws and is mapped to 400 by the global error handler. */
    PlaceOrderCommand toCommand(CustomerId customerId) {
        return new PlaceOrderCommand(customerId, IdempotencyKey.parse(idempotencyKey),
                lines.stream().map(OrderLineRequest::toOrderLine).toList());
    }
}

@NullMarked
public record PlaceOrderResponse(String orderId) {
    static PlaceOrderResponse of(OrderId orderId) {
        return new PlaceOrderResponse(orderId.value().toString());
    }
}
```

## EX-07 — Inbound LLM tool: identity bound by the server (illustrated with LangChain4j)
Rules: ARCH-003, ARCH-007, CONS-007, PRAC-006, PRAC-012, PRAC-015.

The agent method takes the conversation key as `@MemoryId`; the server builds that key from the authenticated
caller. Tools receive it through `@ToolMemoryId`, so the model never supplies an identity. `ConversationKey` is
shared by the agent adapter (which builds the key) and the tools (which parse it), so it lives in a package of the
LLM technology that is neither inbound nor outbound (e.g. `adapter.llm`). What the model sends is parsed as untrusted
input: an invalid value is an expected result, not an exception. Unexpected exceptions are mapped once for all tools,
by the tool error handler set in the composition root (CONS-007), never by a `try`/`catch` in each tool method.

```java
@NullMarked
public final class OrderTools {

    private final OrderUseCase orders;

    public OrderTools(OrderUseCase orders) {
        this.orders = orders;
    }

    @Tool("Returns the status of one of the current customer's orders.")
    public OrderStatusPayload getOrderStatus(
            @ToolMemoryId String conversationKey,
            @P("Order number given by the customer") String orderNumber) {
        CustomerId customerId = ConversationKey.parse(conversationKey).customerId();
        return OrderId.tryParse(orderNumber)
                .map(orderId -> orders.findOrder(new OrderQuery(customerId, orderId))
                        .<OrderStatusPayload>map(OrderStatusPayload.Found::from)
                        .orElseGet(() -> new OrderStatusPayload.NotFound(orderNumber)))
                .orElseGet(() -> new OrderStatusPayload.InvalidOrderNumber(orderNumber));
    }
}

/** What the model reads: owned by the adapter, never a domain object. Each case has its own JSON shape. */
@NullMarked
public sealed interface OrderStatusPayload {
    record Found(String orderNumber, String status, String deliveryDate) implements OrderStatusPayload {
        static Found from(OrderSummary order) {
            return new Found(order.id().value().toString(), order.status().code(), order.deliveryDate().toString());
        }
    }
    record NotFound(String unknownOrderNumber) implements OrderStatusPayload {}
    record InvalidOrderNumber(String invalidOrderNumber) implements OrderStatusPayload {}
}
```

## EX-08 — Composition root
Rules: ARCH-008, CONS-008, JAVA-008, JAVA-009.

```java
@NullMarked
public final class OrderModule {

    /** The only place that knows the concrete classes. Configuration arrives already parsed. */
    public List<HttpEndpoint> httpEndpoints(DSLContext dsl, Clock clock) {
        OrderUseCase orders = new OrderService(
                new SqlOrderRepository(dsl),
                new JooqTransactionAdapter(dsl),
                new OrderPolicy(clock));
        return List.of(new PlaceOrderController(orders)::register);
    }
}
```

## EX-09 — Tests: domain without mocks, service with a hand-written fake
Rules: TEST-001, TEST-005, TEST-006, TEST-008, PRAC-010.

```java
class OrderPolicyTest {

    private static final LocalDate MONDAY = LocalDate.of(2026, 3, 2);
    private final OrderPolicy policy =
            new OrderPolicy(Clock.fixed(MONDAY.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC));

    @Test
    void shouldRejectAnOrderWhenAProductIsOutOfStock() {
        StockSnapshot stock = StockSnapshot.openWith(Map.of(KEYBOARD, 0));

        OrderDecision decision = policy.evaluate(List.of(new OrderLine(KEYBOARD, 1)), stock);

        assertEquals(new OrderDecision.Rejected(RejectionReason.OUT_OF_STOCK), decision);
    }
}

class OrderServiceTest {

    private final InMemoryOrderRepository orders = new InMemoryOrderRepository(Map.of(KEYBOARD, 5));
    private final OrderService service = new OrderService(orders, new DirectTransactions(), policyOpenToday());

    @Test
    void shouldReturnTheSameOrderWhenTheCommandIsReplayed() {
        PlaceOrderCommand command = new PlaceOrderCommand(ALICE, IdempotencyKey.parse("k-1"),
                List.of(new OrderLine(KEYBOARD, 1)));

        PlaceOrderResult first = service.placeOrder(command);
        PlaceOrderResult replay = service.placeOrder(command);

        OrderId placedId = assertInstanceOf(PlaceOrderResult.Placed.class, first).orderId();
        assertEquals(new PlaceOrderResult.AlreadyPlaced(placedId), replay);
        assertEquals(1, orders.count());
    }
}

/** Hand-written fakes: second implementations of the ports, in the test sources (PRAC-010). */
final class InMemoryOrderRepository implements OrderRepositoryPort {
    // Map-based storage; returns what was inserted; no mocking library.
}

final class DirectTransactions implements TransactionPort {
    @Override
    public <T> T inTransaction(Supplier<T> work) {
        return work.get();
    }
}
```

## EX-10 — Architecture test (illustrated with ArchUnit)
Rules: ARCH-002, ARCH-003, ARCH-004, ARCH-009, CONS-001, TEST-003.

```java
@AnalyzeClasses(packages = "com.example.order", importOptions = ImportOption.DoNotIncludeTests.class)
class ArchitectureTest {

    private static final String ROOT = "com.example.order";

    @ArchTest
    static final ArchRule domainOnlyDependsOnTheJdk = classes()
            .that().resideInAPackage(ROOT + ".domain..")
            .should().onlyDependOnClassesThat()
            .resideInAnyPackage(ROOT + ".domain..", "java..", "org.jspecify..");

    @ArchTest
    static final ArchRule inboundAdaptersOnlyCallUseCases = noClasses()
            .that().resideInAPackage(ROOT + ".adapter.inbound..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(ROOT + ".adapter.outbound..", ROOT + ".application.port.outbound..");

    @ArchTest
    static final ArchRule useCasesAreNamedUseCase = classes()
            .that().resideInAPackage(ROOT + ".application.usecase").and().areTopLevelClasses()
            .should().beInterfaces().andShould().haveSimpleNameEndingWith("UseCase");

    // Also: application → domain only; outbound adapters never reach use cases; adapters never use services;
    // ports end with "Port"; classes of the application root end with "Service".
}
```
