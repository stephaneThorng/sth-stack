import type { FastifyInstance, FastifyReply, FastifyRequest } from 'fastify';
import type { OrderUseCase } from '../../../application/usecase/order-use-case.js';
import { requireAuthenticatedCustomer } from './authenticated-customer.js';
import { parseRequest } from './dto/parse-request.js';
import { PlaceOrderRequest, toPlaceOrderCommand } from './dto/place-order-request.js';
import { placeOrderResponse } from './dto/place-order-response.js';
import { problem } from './http-errors.js';

export class PlaceOrderController {
  readonly #orders: OrderUseCase;

  constructor(orders: OrderUseCase) {
    this.#orders = orders;
  }

  register(app: FastifyInstance): void {
    app.post('/api/v1/orders', (request, reply) => this.#placeOrder(request, reply));
  }

  async #placeOrder(request: FastifyRequest, reply: FastifyReply): Promise<FastifyReply> {
    const customerId = requireAuthenticatedCustomer(request); // set by the auth hook, never from the body
    const command = toPlaceOrderCommand(parseRequest(PlaceOrderRequest, request.body), customerId);
    const result = await this.#orders.placeOrder(command);
    switch (result.kind) {
      case 'placed':
        return reply.status(201).send(placeOrderResponse(result.orderId));
      case 'already_placed':
        return reply.status(200).send(placeOrderResponse(result.orderId));
      case 'rejected':
        return problem(reply, 422, result.reason, undefined);
    }
  }
}
