import Fastify, { type FastifyInstance } from 'fastify';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import {
  declareAuthenticatedCustomer,
  setAuthenticatedCustomer,
} from '../../../../src/adapter/inbound/web/authenticated-customer.js';
import { registerHttpErrors } from '../../../../src/adapter/inbound/web/http-errors.js';
import { PlaceOrderController } from '../../../../src/adapter/inbound/web/place-order-controller.js';
import { parseCustomerId } from '../../../../src/domain/customer-id.js';
import { parseOrderId } from '../../../../src/domain/order-id.js';
import { FakeOrderUseCase } from '../fake-order-use-case.js';

const ALICE = '00000000-0000-0000-0000-00000000000a';
const ORDER_ID = parseOrderId('11111111-1111-4111-8111-111111111111');
const VALID_BODY = { idempotencyKey: 'k-1', lines: [{ productId: 'keyboard', quantity: 2 }] };

/** Goes through a real HTTP call (TEST-002) to a server holding the controller, the error mapping and a fake use case. */
describe('PlaceOrderController', () => {
  let orders: FakeOrderUseCase;
  let server: FastifyInstance;
  let baseUrl: string;

  beforeEach(async () => {
    orders = new FakeOrderUseCase();
    server = Fastify();
    declareAuthenticatedCustomer(server);
    // Stands for the authentication hook: it trusts a header only because this is a test.
    server.addHook('onRequest', (request, _reply, done) => {
      const customer = request.headers['x-test-customer'];
      if (typeof customer === 'string') setAuthenticatedCustomer(request, parseCustomerId(customer));
      done();
    });
    registerHttpErrors(server);
    new PlaceOrderController(orders).register(server);
    baseUrl = await server.listen({ port: 0, host: '127.0.0.1' });
  });

  afterEach(async () => {
    await server.close();
  });

  async function post(body: unknown, { isAnonymous = false } = {}): Promise<Response> {
    return fetch(`${baseUrl}/api/v1/orders`, {
      method: 'POST',
      headers: { 'content-type': 'application/json', ...(!isAnonymous && { 'x-test-customer': ALICE }) },
      body: JSON.stringify(body),
    });
  }

  it('should answer 201 with the order id when the order is placed', async () => {
    orders.nextResult = { kind: 'placed', orderId: ORDER_ID };

    const response = await post(VALID_BODY);

    expect(response.status).toBe(201);
    expect(await response.json()).toEqual({ orderId: ORDER_ID });
  });

  it('should answer 200 with the first order id when the command is replayed', async () => {
    orders.nextResult = { kind: 'already_placed', orderId: ORDER_ID };

    const response = await post(VALID_BODY);

    expect(response.status).toBe(200);
    expect(await response.json()).toEqual({ orderId: ORDER_ID });
  });

  it('should answer 422 with a problem when the order is rejected', async () => {
    orders.nextResult = { kind: 'rejected', reason: 'out_of_stock' };

    const response = await post(VALID_BODY);

    expect(response.status).toBe(422);
    expect(response.headers.get('content-type')).toContain('application/problem+json');
    expect(await response.json()).toMatchObject({ type: 'https://example.com/problems/out_of_stock', status: 422 });
  });

  it('should answer 400 naming the field when the idempotency key is missing', async () => {
    const response = await post({ lines: VALID_BODY.lines });

    expect(response.status).toBe(400);
    expect(JSON.stringify(await response.json())).toContain('idempotencyKey');
  });

  it('should answer 400 when a quantity is not a positive integer', async () => {
    const response = await post({ idempotencyKey: 'k-1', lines: [{ productId: 'keyboard', quantity: 0 }] });

    expect(response.status).toBe(400);
  });

  it('should answer 401 without an authenticated customer', async () => {
    const response = await post(VALID_BODY, { isAnonymous: true });

    expect(response.status).toBe(401);
  });

  it('should place the order for the authenticated customer whatever the body says', async () => {
    orders.nextResult = { kind: 'placed', orderId: ORDER_ID };

    await post({ ...VALID_BODY, customerId: '00000000-0000-0000-0000-00000000000b' });

    expect(orders.lastCommand?.customerId).toBe(parseCustomerId(ALICE));
  });
});
