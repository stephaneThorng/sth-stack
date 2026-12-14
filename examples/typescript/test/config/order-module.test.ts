import { generateText, stepCountIs } from 'ai';
import { describe, expect, it } from 'vitest';
import { createOrderTools } from '../../src/adapter/inbound/llm/order-tools.js';
import { hideToolErrors } from '../../src/config/order-module.js';
import { parseCustomerId } from '../../src/domain/customer-id.js';
import { FakeOrderUseCase } from '../adapter/inbound/fake-order-use-case.js';
import { modelCalling } from '../adapter/inbound/llm/model-calling.js';

describe('hideToolErrors', () => {
  it('should hide the cause of a tool error from the model and log it', async () => {
    const failing = new FakeOrderUseCase();
    failing.findOrder = () => Promise.reject(new Error('connection refused to db:5432'));
    const logged: unknown[] = [];

    const model = modelCalling('getOrderStatus', { orderNumber: '11111111-1111-4111-8111-111111111111' });

    await generateText({
      model,
      tools: hideToolErrors(createOrderTools(failing), { error: (details: unknown) => logged.push(details) }),
      toolsContext: { getOrderStatus: { customerId: parseCustomerId('00000000-0000-0000-0000-00000000000a') } },
      prompt: 'Where is my order?',
      stopWhen: stepCountIs(2),
    });

    const readByTheModel = JSON.stringify(model.doGenerateCalls[1]?.prompt);
    expect(readByTheModel).toContain('The tool getOrderStatus failed. Tell the customer to try again later.');
    expect(readByTheModel).not.toContain('db:5432');
    expect(logged).toMatchObject([{ tool: 'getOrderStatus', err: { message: 'connection refused to db:5432' } }]);
  });
});
