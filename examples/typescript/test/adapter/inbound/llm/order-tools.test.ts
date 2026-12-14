import { generateText, stepCountIs } from 'ai';
import { describe, expect, it } from 'vitest';
import { createOrderTools } from '../../../../src/adapter/inbound/llm/order-tools.js';
import { parseCustomerId, type CustomerId } from '../../../../src/domain/customer-id.js';
import { parseOrderId } from '../../../../src/domain/order-id.js';
import { FakeOrderUseCase } from '../fake-order-use-case.js';
import { modelCalling } from './model-calling.js';

const ALICE = parseCustomerId('00000000-0000-0000-0000-00000000000a');
const BOB = parseCustomerId('00000000-0000-0000-0000-00000000000b');
const ORDER_ID = parseOrderId('11111111-1111-4111-8111-111111111111');
const ORDER = { id: ORDER_ID, status: 'placed', deliveryDate: Temporal.PlainDate.from('2026-03-04') } as const;

/** Calls the tool through the SDK, as the model would: the test sees the schema the model gets and what it reads. */
describe('order tools', () => {
  const orders = new FakeOrderUseCase();
  orders.store({ customerId: BOB, orderId: ORDER_ID }, ORDER);
  orders.store({ customerId: ALICE, orderId: ORDER_ID }, ORDER);

  async function getOrderStatus(customer: CustomerId, input: unknown) {
    const model = modelCalling('getOrderStatus', input);
    const result = await generateText({
      model,
      tools: createOrderTools(orders),
      toolsContext: { getOrderStatus: { customerId: customer } },
      prompt: 'Where is my order?',
      stopWhen: stepCountIs(1),
    });
    return { model, content: result.steps[0]?.content.find((part) => part.type === 'tool-result')?.output };
  }

  it('should return the status of an order of the current customer', async () => {
    const { content } = await getOrderStatus(ALICE, { orderNumber: ORDER_ID });

    expect(content).toEqual({ outcome: 'found', orderNumber: ORDER_ID, status: 'placed', deliveryDate: '2026-03-04' });
  });

  it('should answer unknown for an order of another customer', async () => {
    const carol = parseCustomerId('00000000-0000-0000-0000-00000000000c');

    const { content } = await getOrderStatus(carol, { orderNumber: ORDER_ID });

    expect(content).toEqual({ outcome: 'not_found', orderNumber: ORDER_ID });
  });

  it('should answer invalid for an order number that is not an identifier', async () => {
    const { content } = await getOrderStatus(ALICE, { orderNumber: 'my last order' });

    expect(content).toEqual({ outcome: 'invalid_order_number', orderNumber: 'my last order' });
  });

  it('should let the model provide only the order number', async () => {
    const { model } = await getOrderStatus(ALICE, { orderNumber: ORDER_ID });

    const [tool] = model.doGenerateCalls[0]?.tools ?? [];
    expect(tool?.type === 'function' && Object.keys(tool.inputSchema.properties ?? {})).toEqual(['orderNumber']);
  });
});
