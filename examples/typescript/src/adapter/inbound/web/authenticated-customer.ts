import type { FastifyInstance, FastifyRequest } from 'fastify';
import type { CustomerId } from '../../../domain/customer-id.js';

/** Thrown when no hook authenticated the caller: mapped to 401 by registerHttpErrors. */
export class UnauthorizedError extends Error {
  override readonly name = 'UnauthorizedError';
}

const DECORATOR = 'authenticatedCustomer';

/** Declares the request field the authentication hook fills. Identity never comes from the request body (PRAC-006). */
export function declareAuthenticatedCustomer(app: FastifyInstance): void {
  app.decorateRequest(DECORATOR, undefined);
}

/** Called by the authentication hook, once it has verified the caller. */
export function setAuthenticatedCustomer(request: FastifyRequest, customerId: CustomerId): void {
  request.setDecorator(DECORATOR, customerId);
}

/** Reads the verified customer. @throws UnauthorizedError when no hook authenticated the caller */
export function requireAuthenticatedCustomer(request: FastifyRequest): CustomerId {
  const customerId = request.getDecorator<CustomerId | undefined>(DECORATOR);
  if (customerId === undefined) {
    throw new UnauthorizedError();
  }
  return customerId;
}
