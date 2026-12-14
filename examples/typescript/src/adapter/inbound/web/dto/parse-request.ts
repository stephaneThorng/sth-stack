import { z } from 'zod';

/** The request does not match its schema: mapped to 400 by registerHttpErrors, with what is wrong. */
export class InvalidRequestError extends Error {
  override readonly name = 'InvalidRequestError';
}

/** Parses once, at the boundary (PRAC-015): what comes out is typed and valid. */
export function parseRequest<T>(schema: z.ZodType<T>, value: unknown): T {
  const parsed = schema.safeParse(value);
  if (!parsed.success) {
    throw new InvalidRequestError(z.prettifyError(parsed.error));
  }
  return parsed.data;
}
