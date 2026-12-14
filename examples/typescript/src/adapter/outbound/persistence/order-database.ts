import { Kysely, PostgresDialect } from 'kysely';
import pg from 'pg';

/** The tables as the database returns them. A repository generates this from its schema; here it is written by hand. */
export interface OrderTables {
  stock: { product_id: string; quantity: number };
  closed_days: { day: string };
  orders: {
    id: string;
    customer_id: string;
    idempotency_key: string;
    status: string;
    order_date: string;
    delivery_date: string;
  };
  order_lines: { order_id: string; product_id: string; quantity: number };
}

export type OrderDatabase = Kysely<OrderTables>;

export function createDatabase(connectionString: string): OrderDatabase {
  // A date stays the text 2026-03-02: the default parser turns it into a Date at midnight in the server's time zone.
  const types = new pg.TypeOverrides();
  types.setTypeParser(pg.types.builtins.DATE, (value) => value);
  return new Kysely<OrderTables>({ dialect: new PostgresDialect({ pool: new pg.Pool({ connectionString, types }) }) });
}
