# Architecture

Hexagonal architecture (ports and adapters). The business core knows nothing about the outside world; everything
technical plugs into it through interfaces it owns.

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

### ARCH-001 — Layers: domain, application, adapters, composition root; one hexagon per feature
**MUST.** Organize each feature into `domain`, `application` (use cases, outbound ports, services) and
`adapter` (`inbound`, `outbound`), plus one composition root for the whole application. A feature is a vertical
slice (ordering, billing…), not a technical layer.
*Why:* a reader finds any piece of code from two questions: which feature, which role.
*Checked by:* review.

### ARCH-002 — Dependencies point inward; the domain does no I/O and uses no framework
**MUST.** Adapters depend on the application, the application depends on the domain, never the reverse. The domain
depends only on the language's standard library: no framework, no database, no HTTP, no logging, no I/O.
*Why:* business rules stay testable in milliseconds and survive any change of technology.
*Checked by:* architecture test (framework dependencies), review (I/O through the standard library).

### ARCH-003 — Inbound adapters only call use case interfaces
**MUST.** A controller, consumer, LLM tool or job calls a use case interface. It never calls an outbound port, a
repository, another adapter, or a service class directly.
*Why:* every entry point goes through the same business path, with the same rules and transactions.
*Checked by:* architecture test.

```
OrderController → PlaceOrderUseCase        ✔
OrderController → OrderRepositoryPort      ✘  skips the business rules
OrderController → PlaceOrderService        ✘  couples the adapter to an implementation
```

### ARCH-004 — Outbound adapters implement a port; adapters never depend on each other, on services, or call use cases
**MUST.** An outbound adapter implements exactly the port it serves and nothing else. Inbound and outbound adapters
do not know each other, and adapters of different technologies do not know each other; classes inside one adapter
(an adapter and its client, its mapper) may. No adapter depends on a service class.
*Why:* an adapter can be replaced or faked without touching anything else.
*Checked by:* architecture test (inbound/outbound, services, use cases), review (between technologies).

```
SqlOrderRepository implements OrderRepositoryPort   ✔
SqlOrderRepository → PlaceOrderUseCase              ✘  an outbound adapter never drives the application
```

### ARCH-005 — Business decisions live in the domain, as pure rules with an injected clock
**MUST.** Any decision (is this allowed, how much, which one) is made by a domain object or policy that receives
everything it needs as input, including the current time through an injected clock. Repositories store and load;
adapters translate; services orchestrate. None of them decides. Interpreting external input (parsing, matching
what a user typed to a known item) is translation: it stays in the adapter (PRAC-015).
*Why:* a rule written once, in one place, tested without infrastructure.
*Checked by:* review.

### ARCH-006 — Transactions go through a port and are opened by the application
**SHOULD.** When several writes must succeed or fail together, the service opens the transaction through a
transaction port and calls the repositories inside it. Adapters never open a transaction on their own initiative.
*Why:* the unit of consistency is a business decision, not a technical one.
*Checked by:* review.

### ARCH-007 — Adapters own their DTOs; domain objects never cross a boundary as is
**SHOULD.** What goes out (HTTP response, message, LLM tool output) or comes in is a type defined in the adapter,
mapped from or to the domain. Never serialize a domain object directly.
*Why:* renaming a domain field must not silently change a public contract or what a model reads.
*Checked by:* review.

### ARCH-008 — Everything is wired in the composition root
**MUST.** Objects are created and connected in the composition root only. Business code receives its dependencies
through its constructor and never instantiates an adapter, reads the environment, or looks up a global.
*Why:* one place shows the whole application; any dependency can be replaced in a test.
*Checked by:* review.

### ARCH-009 — An architecture test enforces ARCH-002 to ARCH-004
**MUST.** Each repository has an automated test that fails when a dependency breaks ARCH-002, ARCH-003 or ARCH-004.
It runs with the normal build. It also checks the naming rules that a tool can check (CONS-001).
*Why:* a boundary that is not checked erodes at the first deadline.
*Checked by:* build.

### ARCH-010 — Structural decisions are recorded as ADRs
**SHOULD.** A decision that shapes the code beyond one change (a new module, a framework, a persistence model, an
accepted deviation from these conventions) is recorded as an Architecture Decision Record in `docs/adr/`: context,
options considered, decision, consequences. An ADR is never edited after acceptance; a new ADR supersedes it.
*Why:* the next person, or agent, needs the why to avoid undoing a decision by accident.
*Checked by:* review.

### ARCH-011 — Public HTTP APIs are versioned, backward compatible within a version, with Problem Details errors
**SHOULD.** Public paths carry a major version (`/api/v1/...`). Within a version, changes are backward compatible: add
optional fields or endpoints, never remove, rename or change the meaning of one. Errors use the Problem Details format
(RFC 9457) with a stable `type` per kind of error.
*Why:* clients upgrade on their own schedule, and every error is handled the same way.
*Checked by:* review.

### ARCH-012 — An applied migration is never edited; breaking schema changes go expand, migrate, contract
**MUST.** A migration that has run in a shared environment is never edited: a new migration follows it. A change that
would break the running version (rename, drop, new required column) is split: expand (add the new form), migrate the
data and the code, then contract (remove the old form) in a later release.
*Why:* edited migrations break existing databases, and a single breaking step breaks the version still running.
*Checked by:* review (the migration tool refuses an edited migration whose checksum changed).
