/** The only source of time (PRAC-003). Carries the shop's time zone, which defines "today". */
export interface Clock {
  now(): Temporal.Instant;
  readonly timeZone: string;
}

export function systemClock(timeZone: string): Clock {
  return { now: () => Temporal.Now.instant(), timeZone };
}

export function fixedClock(instant: Temporal.Instant, timeZone: string): Clock {
  return { now: () => instant, timeZone };
}

export function today(clock: Clock): Temporal.PlainDate {
  return clock.now().toZonedDateTimeISO(clock.timeZone).toPlainDate();
}
