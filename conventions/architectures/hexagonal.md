# Hexagonal architecture

Optional: a repository follows this file when its `AGENTS.md` says so (ARCH-013). It fits an application with
several entry points (HTTP, messages, LLM tools, jobs) and business rules worth isolating from them, and a legacy
code base being moved piece by piece behind ports. A small service, a script or a CRUD over one table does not need
it. The core rules still apply; this file adds the layers, their dependencies and their names.

```
            inbound adapters                                   outbound adapters
   (HTTP controllers, message consumers,             (persistence, external APIs, LLM clients,
        LLM tools, scheduled jobs, CLI)                       clocks, queues, files)
                  │                                                   │
                  │ calls                                             │ implements
                  ▼                                                   ▼
        ┌───────────────────── application ──────────────────────────────┐
        │  use case interfaces (inbound ports)   outbound ports          │
        │  services implementing the use cases, orchestrating the ports  │
        │            ┌──────────────── domain ─────────────────┐         │
        │            │ entities, value objects, policies (rules) │         │
        │            └───────────────────────────────────────────┘         │
        └──────────────────────────────────────────────────────────────────┘
   composition root: instantiates every class and wires adapters to ports (the only place that knows them all)
```

In these terms: the business operation of ARCH-006 is a service opening the transaction through a transaction port;
the external formats of ARCH-007 are DTOs owned by the adapters; the dependency check of ARCH-009 is an architecture
test that enforces HEXA-001 to HEXA-004 with ARCH-002.

### HEXA-001 — Layers: domain, application, adapters, composition root; one hexagon per feature
**MUST.** Organize each feature into `domain`, `application` (use cases, outbound ports, services) and
`adapter` (`inbound`, `outbound`), plus one composition root for the whole application. A feature is a vertical
slice (ordering, billing…), not a technical layer.
*Why:* a reader finds any piece of code from two questions: which feature, which role.
*Checked by:* review.
*Replaces:* ARCH-001 (before 0.5.0)

### HEXA-002 — Inbound adapters only call use case interfaces
**MUST.** A controller, consumer, LLM tool or job calls a use case interface. It never calls an outbound port, a
repository, another adapter, or a service class directly.
*Why:* every entry point goes through the same business path, with the same rules and transactions.
*Checked by:* architecture test.
*Replaces:* ARCH-003 (before 0.5.0)

```
OrderController → PlaceOrderUseCase        ✔
OrderController → OrderRepositoryPort      ✘  skips the business rules
OrderController → PlaceOrderService        ✘  couples the adapter to an implementation
```

### HEXA-003 — Outbound adapters implement a port; adapters never depend on each other, on services, or call use cases
**MUST.** An outbound adapter implements exactly the port it serves and nothing else. Inbound and outbound adapters
do not know each other, and adapters of different technologies do not know each other; classes inside one adapter
(an adapter and its client, its mapper) may. No adapter depends on a service class.
*Why:* an adapter can be replaced or faked without touching anything else.
*Checked by:* architecture test (inbound/outbound, services, use cases), review (between technologies).
*Replaces:* ARCH-004 (before 0.5.0)

```
SqlOrderRepository ⇢ OrderRepositoryPort           ✔  realizes the port it serves
SqlOrderRepository → PlaceOrderUseCase              ✘  an outbound adapter never drives the application
```

### HEXA-004 — Application naming: `XxxUseCase`, `XxxService`, `XxxPort`
**SHOULD.** Name application types by their role:

| Element | Name | Example |
|---|---|---|
| Use case interface (inbound port), one per capability (PRAC-014) | `<Capability>UseCase` | `OrderUseCase` |
| Its implementation | `<Capability>Service` | `OrderService` |
| Outbound port | `<Concept><Role>Port` | `OrderRepositoryPort`, `PaymentGatewayPort` |
| Pure business rule in the domain | `<Concept>Policy` | `DiscountPolicy` |

*Why:* the name alone says which layer a type belongs to and what it may depend on.
*Checked by:* architecture test (where the repository has naming rules), review.
*Replaces:* CONS-001 (before 0.5.0)

### HEXA-005 — Adapter naming `<Tech><Concept><Role>`; `XxxCommand`, `XxxQuery`, `XxxResult`
**SHOULD.** Name adapters after their technology, concept and role, and use case inputs and outputs after their intent:

| Element | Name | Example |
|---|---|---|
| Outbound adapter | `<Tech><Concept><Role>` | `SqlOrderRepository`, `StripePaymentGateway` |
| Inbound adapter | `<Action>Controller`, `<Concept>Tools`, `<Event>Consumer` | `PlaceOrderController` |
| Write input | `<Action>Command` | `PlaceOrderCommand` |
| Read input | `<Concept>Query` | `OrderQuery`, `OrderHistoryQuery` |
| Write output | `<Action>Result` | `PlaceOrderResult` |
| Read output | `<Concept>Summary` or `<Concept>View` | `OrderSummary` |
| Adapter data contract | `<Concept>Request`, `<Concept>Response`, `<Concept>Payload` | `PlaceOrderRequest` |

*Why:* consistent names make search and imitation reliable, for people and for tools.
*Checked by:* review.
*Replaces:* CONS-002 (before 0.5.0)
