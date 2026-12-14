import { tool } from 'ai';
import { z } from 'zod';
import type { OrderUseCase } from '../../../application/usecase/order-use-case.js';
import { parseCustomerId } from '../../../domain/customer-id.js';
import { tryParseOrderId } from '../../../domain/order-id.js';
import { foundPayload, type OrderStatusPayload } from './order-status-payload.js';

/**
 * Tools the model may call. The customer is the tool context, set by the server from the authenticated caller for
 * each call (toolsContext): the model never supplies an identity (PRAC-006). No try/catch: unexpected errors go to
 * hideToolErrors in the composition root.
 */
export function createOrderTools(orders: OrderUseCase) {
  return {
    getOrderStatus: tool({
      description: "Returns the status and delivery date of one of the current customer's orders.",
      inputSchema: z.object({ orderNumber: z.string().describe('Order number given by the customer') }),
      contextSchema: z.object({ customerId: z.string() }),
      execute: async ({ orderNumber }, { context }): Promise<OrderStatusPayload> => {
        const customerId = parseCustomerId(context.customerId);
        const orderId = tryParseOrderId(orderNumber);
        if (orderId === undefined) {
          return { outcome: 'invalid_order_number', orderNumber };
        }
        const order = await orders.findOrder({ customerId, orderId });
        return order === undefined ? { outcome: 'not_found', orderNumber } : foundPayload(order);
      },
    }),
  };
}
