import type { RejectionReason } from './rejection-reason.js';

export type OrderDecision =
  | { readonly kind: 'accepted'; readonly orderDate: Temporal.PlainDate; readonly deliveryDate: Temporal.PlainDate }
  | { readonly kind: 'rejected'; readonly reason: RejectionReason };
