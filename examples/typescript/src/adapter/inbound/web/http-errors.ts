import type { FastifyError, FastifyInstance, FastifyReply } from 'fastify';
import { InvalidValueError } from '../../../domain/invalid-value-error.js';
import { UnauthorizedError } from './authenticated-customer.js';
import { InvalidRequestError } from './dto/parse-request.js';
import type { ProblemDetail } from './dto/problem-detail.js';

const PROBLEM_TYPES = 'https://example.com/problems/';

/** The single error mapping of the HTTP boundary (CONS-005), in the Problem Details format (ARCH-008). */
export function registerHttpErrors(app: FastifyInstance): void {
  app.setErrorHandler((error: FastifyError, request, reply) => {
    if (error instanceof InvalidRequestError || error instanceof InvalidValueError) {
      return problem(reply, 400, 'invalid_request', error.message);
    }
    if (error instanceof UnauthorizedError) {
      return problem(reply, 401, 'unauthorized', undefined);
    }
    if (error.statusCode !== undefined && error.statusCode < 500) {
      return problem(reply, error.statusCode, 'invalid_request', error.message); // the framework's own: invalid JSON
    }
    request.log.error({ err: error }, 'request failed');
    return problem(reply, 500, 'internal_error', undefined);
  });
}

export function problem(reply: FastifyReply, status: number, code: string, detail: string | undefined): FastifyReply {
  const body: ProblemDetail = {
    type: PROBLEM_TYPES + code,
    title: code,
    status,
    ...(detail !== undefined && { detail }),
  };
  return reply.status(status).type('application/problem+json').send(JSON.stringify(body));
}
