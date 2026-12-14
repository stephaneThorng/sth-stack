import type { Brand } from './brand.js';
import { InvalidValueError } from './invalid-value-error.js';
import { normalizedUuid } from './uuid.js';

export type OrderId = Brand<string, 'OrderId'>;

export function newOrderId(): OrderId {
  return crypto.randomUUID() as OrderId;
}

/** Parses input a boundary already trusts. @throws InvalidValueError when the value is not a UUID */
export function parseOrderId(raw: string): OrderId {
  const orderId = tryParseOrderId(raw);
  if (orderId === undefined) {
    throw new InvalidValueError(`not an order id: ${raw}`);
  }
  return orderId;
}

/** Parses untrusted input (model output, free text): an invalid value is an expected outcome, not an error. */
export function tryParseOrderId(raw: string): OrderId | undefined {
  return normalizedUuid(raw) as OrderId | undefined;
}
