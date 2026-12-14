import type { Brand } from './brand.js';
import { InvalidValueError } from './invalid-value-error.js';
import { normalizedUuid } from './uuid.js';

export type CustomerId = Brand<string, 'CustomerId'>;

/** Parses a verified identity. @throws InvalidValueError when the value is not a UUID */
export function parseCustomerId(raw: string): CustomerId {
  const value = normalizedUuid(raw);
  if (value === undefined) {
    throw new InvalidValueError(`not a customer id: ${raw}`);
  }
  return value as CustomerId;
}
