import { InvalidValueError } from './invalid-value-error.js';
import type { ProductId } from './product-id.js';

export interface OrderLine {
  readonly productId: ProductId;
  readonly quantity: number;
}

/** @throws InvalidValueError when the quantity is not a whole number of at least 1 */
export function orderLine(productId: ProductId, quantity: number): OrderLine {
  if (!Number.isInteger(quantity) || quantity < 1) {
    throw new InvalidValueError('a quantity is a whole number of at least 1');
  }
  return { productId, quantity };
}
