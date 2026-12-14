import type { ToolSet } from 'ai';
import Fastify, { type FastifyBaseLogger, type onRequestHookHandler } from 'fastify';
import { createOrderTools } from '../adapter/inbound/llm/order-tools.js';
import { declareAuthenticatedCustomer } from '../adapter/inbound/web/authenticated-customer.js';
import { registerHttpErrors } from '../adapter/inbound/web/http-errors.js';
import { PlaceOrderController } from '../adapter/inbound/web/place-order-controller.js';
import { KyselyTransactionAdapter } from '../adapter/outbound/persistence/kysely-transaction-adapter.js';
import type { OrderDatabase } from '../adapter/outbound/persistence/order-database.js';
import { SqlOrderRepository } from '../adapter/outbound/persistence/sql-order-repository.js';
import { OrderService } from '../application/order-service.js';
import type { OrderUseCase } from '../application/usecase/order-use-case.js';
import type { Clock } from '../domain/clock.js';
import { OrderPolicy } from '../domain/order-policy.js';

/** The only place that knows the concrete classes (ARCH-005). Configuration arrives already parsed (CONS-006). */
export class OrderModule {
  readonly #orders: OrderUseCase;
  readonly #logger: FastifyBaseLogger;

  /**
   * @param database shared by the repository and the transaction adapter
   * @param shopClock in the shop's time zone, which defines "today"
   */
  constructor(database: OrderDatabase, shopClock: Clock, logger: FastifyBaseLogger) {
    const transactions = new KyselyTransactionAdapter(database);
    this.#orders = new OrderService(new SqlOrderRepository(transactions), transactions, new OrderPolicy(shopClock));
    this.#logger = logger;
  }

  /** @param authenticate verifies the caller and calls setAuthenticatedCustomer, or rejects the request */
  httpServer(authenticate: onRequestHookHandler) {
    const app = Fastify({ loggerInstance: this.#logger });
    declareAuthenticatedCustomer(app);
    app.addHook('onRequest', authenticate);
    registerHttpErrors(app);
    const endpoints = [new PlaceOrderController(this.#orders)];
    endpoints.forEach((endpoint) => {
      endpoint.register(app);
    });
    return app;
  }

  /** Passed to generateText with toolsContext set from the authenticated customer. */
  llmTools() {
    return hideToolErrors(createOrderTools(this.#orders), this.#logger);
  }
}

/** The single error mapping of the tool boundary (CONS-005): the model reads a neutral text, the log the cause. */
export function hideToolErrors<TOOLS extends ToolSet>(tools: TOOLS, logger: Pick<FastifyBaseLogger, 'error'>): TOOLS {
  const hidden = Object.entries(tools).map(([name, each]) => {
    const execute = each.execute;
    if (execute === undefined) {
      return [name, each];
    }
    const guarded: typeof execute = async (input, options) => {
      try {
        const output: unknown = await execute(input, options);
        return output;
      } catch (error) {
        logger.error({ err: error, tool: name }, 'tool failed');
        // The model reads the message only; the cause stays on the server side.
        throw new Error(`The tool ${name} failed. Tell the customer to try again later.`, { cause: error });
      }
    };
    return [name, { ...each, execute: guarded }];
  });
  return Object.fromEntries(hidden) as TOOLS;
}
