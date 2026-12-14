/** A value breaks an invariant. Thrown on input a boundary should have rejected: mapped to 400 at the HTTP boundary. */
export class InvalidValueError extends Error {
  override readonly name = 'InvalidValueError';
}
