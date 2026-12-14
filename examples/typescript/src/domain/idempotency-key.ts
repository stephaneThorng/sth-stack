import type { Brand } from './brand.js';
import { InvalidValueError } from './invalid-value-error.js';

/** Chosen by the client; the same key sent twice by the same customer means the same order (PRAC-016). */
export type IdempotencyKey = Brand<string, 'IdempotencyKey'>;

const MAX_LENGTH = 64;

/** @throws InvalidValueError when the key is blank or longer than 64 characters */
export function parseIdempotencyKey(raw: string): IdempotencyKey {
  const value = raw.trim();
  if (value === '' || value.length > MAX_LENGTH) {
    throw new InvalidValueError(`an idempotency key has 1 to ${String(MAX_LENGTH)} characters`);
  }
  return value as IdempotencyKey;
}
