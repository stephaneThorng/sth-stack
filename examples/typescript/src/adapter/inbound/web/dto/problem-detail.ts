/** RFC 9457 Problem Details: a stable type per kind of error (ARCH-011). */
export interface ProblemDetail {
  readonly type: string;
  readonly title: string;
  readonly status: number;
  readonly detail?: string;
}
