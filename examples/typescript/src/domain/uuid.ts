const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;

/** Lower-cases first: the database returns lower-case identifiers, and branded strings are compared with ===. */
export function normalizedUuid(raw: string): string | undefined {
  const value = raw.trim().toLowerCase();
  return UUID.test(value) ? value : undefined;
}
