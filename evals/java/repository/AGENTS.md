# AGENTS.md

## What this repo is
Order service: customers place orders over HTTP and ask an assistant about them through LLM tools. Entry points:
`POST /api/v1/orders` (`PlaceOrderController`) and the tool `OrderTools.getOrderStatus`. There is no runnable
application: the HTTP server and the tools are built by `OrderModule` and exercised by the tests.

## Mandatory reading
A trivial change (text, comment, configuration value, a rename inside one file) needs only this file. Before
creating a building block or changing a behavior, read:
1. `docs/conventions/architecture.md`, `docs/conventions/consistency.md`, `docs/conventions/code-design.md` and
   `docs/GLOSSARY.md`.
2. `docs/conventions/languages/java.md`, and `docs/conventions/languages/java-examples.md` when writing a new
   building block.
3. `docs/conventions/testing.md` before writing a test; `docs/conventions/good-practices.md` before touching external
   input, identity, time, errors, logs or configuration; `docs/conventions/operations.md` before adding an outbound
   call, a cache, an in-memory store or a log; `docs/adr/` before a structural change.
4. `docs/conventions/llm.md` before changing a prompt, a tool or the agent.
5. `docs/DEVIATIONS.md` before imitating existing code: imitate the examples and the conventions, not a listed gap.

## Definition of done
- Every behavior change comes with its tests, written first (TEST-005). Test methods are named `shouldXxx`.
- The diff contains only what the task requires (CONS-010). A gap you notice outside the task (rule identifier,
  file) is reported in your final answer, not fixed.
- `./gradlew build` is green (TEST-007). With no runnable application, the real exercise of a change visible from
  outside (TEST-009) is the HTTP test through a real call or the tool test through LangChain4j's executor.

## Stack
- Java 25, Gradle 9 (Kotlin DSL), Error Prone + NullAway (JSpecify mode).
- Javalin 7 (HTTP), Jackson (JSON), jOOQ without code generation (SQL), LangChain4j (LLM tools), SLF4J (logs).
- JUnit 6, Testcontainers with PostgreSQL 17, ArchUnit.

## Commands
There is no CI: every check runs locally. Validation ladder:
```sh
./gradlew test --tests "*OrderServiceTest"   # 1. one test class while iterating
./gradlew test                               # 2. every test before finishing
./gradlew build                              # 3. full check to declare done
```
`SqlOrderRepositoryTest` needs Docker: without it the test fails, it is never skipped.

## Layout
`$M` = `src/main/java/com/example/order`, `$T` = `src/test/java/com/example/order`. One Gradle module.

| Hexagon part | Where |
|---|---|
| Composition root | `$M/config/OrderModule.java` |
| Domain | `$M/domain/` |
| Application | `$M/application/` (services), `$M/application/usecase/` (use case interfaces), `$M/application/port/outbound/` (ports) |
| Inbound adapters | `$M/adapter/inbound/web/` (Javalin, DTOs in `dto/`), `$M/adapter/inbound/llm/` (LangChain4j `@Tool` classes) |
| Outbound adapters | `$M/adapter/outbound/persistence/` (jOOQ) |
| Shared by the LLM adapters | `$M/adapter/llm/` (`ConversationKey`) |

## How the conventions are enforced here
| Rules | Mechanism |
|---|---|
| ARCH-002 to ARCH-004, ARCH-009, CONS-001, TEST-003 | `$T/ArchitectureTest.java` |
| PRAC-001, JAVA-001 | NullAway as a compile error on production code |
| PRAC-012, JAVA-004 | The compiler checks `switch` exhaustiveness over sealed interfaces; review checks there is no `default` |
| TEST-002, TEST-004, PRAC-008 | `$T/adapter/outbound/persistence/SqlOrderRepositoryTest.java` against PostgreSQL, with the concurrency test |
| Everything else | Review |

## Recipes
**Add a use case** — imitate EX-02, EX-03, EX-04, EX-09.
1. A method on `OrderUseCase`, or a new `$M/application/usecase/XxxUseCase.java`, with its records nested inside.
2. Port methods on `OrderRepositoryPort` or a new `XxxPort`; the in-memory fake `$T/application/InMemoryOrderRepository`
   implements them too.
3. Decisions in a policy under `$M/domain/`, tested alone with a fixed clock.
4. The service, tested with the fakes of `$T/application/`. Wire it in `OrderModule`. New terms go into
   `docs/GLOSSARY.md`.

**Add an LLM tool** — imitate EX-07.
1. A method on `OrderTools` (or a new `<Concept>Tools`), calling a use case. Identity comes from `@ToolMemoryId`
   parsed by `ConversationKey`, never from a parameter. Typed payload, no `try`/`catch`.
2. Test it in `$T/adapter/inbound/llm/` through `DefaultToolExecutor`, with the fake `$T/adapter/inbound/FakeOrderUseCase`.
3. A new tool class goes into `OrderModule.llmTools`.

**Add an HTTP endpoint** — imitate EX-06.
1. A controller in `$M/adapter/inbound/web/` with `register(RoutesConfig)`; DTOs in `dto/`. The customer comes from
   `AuthenticatedCustomer.require(ctx)`. Errors go through `HttpErrors` (Problem Details).
2. Add it to the endpoints of `OrderModule.httpServer`.
3. Test it through a real HTTP call, as `$T/adapter/inbound/web/PlaceOrderControllerTest` does.

**Change the schema or a query** — imitate EX-05.
1. The schema is `src/test/resources/schema.sql` (the example has no production database, hence no migration tool).
2. Tables and columns are constants in `$M/adapter/outbound/persistence/OrderSchema.java`.
3. Test against PostgreSQL in `SqlOrderRepositoryTest`.

## Pitfalls
- NullAway is an error: classes are `@NullMarked`, nullable values `@Nullable`. NullAway is off on test code.
- `jOOQ` code is not generated here: a new column needs its constant in `OrderSchema`.
- Repositories join the transaction of `JooqTransactionAdapter` only through the same `DSLContext`, built with a
  `ThreadLocalTransactionProvider`.
- An `IllegalArgumentException` thrown while handling a request becomes a 400 (`HttpErrors`).

## Conventions version
