import { InvalidValueError } from './invalid-value-error.js';

export type OrderStatus = 'placed';

const STATUSES: readonly OrderStatus[] = ['placed'];

/** Reads a stored code. @throws InvalidValueError for a code no status has */
export function parseOrderStatus(code: string): OrderStatus {
  const status = STATUSES.find((each) => each === code);
  if (status === undefined) {
    throw new InvalidValueError(`unknown order status ${code}`);
  }
  return status;
}
