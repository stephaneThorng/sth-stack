import type { Brand } from './brand.js';
import { InvalidValueError } from './invalid-value-error.js';

export type ProductId = Brand<string, 'ProductId'>;

/** @throws InvalidValueError when the value is blank */
export function productId(raw: string): ProductId {
  if (raw.trim() === '') {
    throw new InvalidValueError('a product id must not be blank');
  }
  return raw as ProductId;
}
