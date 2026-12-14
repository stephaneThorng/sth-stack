import { z } from 'zod';
import { placeOrderCommand, type PlaceOrderCommand } from '../../../../application/usecase/order-use-case.js';
import type { CustomerId } from '../../../../domain/customer-id.js';
import { parseIdempotencyKey } from '../../../../domain/idempotency-key.js';
import { orderLine } from '../../../../domain/order-line.js';
import { productId } from '../../../../domain/product-id.js';

/** Unknown fields are dropped: a forged customerId is never read. */
export const PlaceOrderRequest = z.object({
  idempotencyKey: z.string().min(1).max(64),
  lines: z.array(z.object({ productId: z.string().min(1), quantity: z.int().min(1) })).min(1),
});

export type PlaceOrderRequest = z.infer<typeof PlaceOrderRequest>;

export function toPlaceOrderCommand(request: PlaceOrderRequest, customerId: CustomerId): PlaceOrderCommand {
  return placeOrderCommand(
    customerId,
    parseIdempotencyKey(request.idempotencyKey),
    request.lines.map((line) => orderLine(productId(line.productId), line.quantity)),
  );
}
