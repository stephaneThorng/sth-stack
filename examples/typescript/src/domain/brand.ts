declare const brand: unique symbol;

/** A primitive the type system tells apart from other primitives: an OrderId is not any string. */
export type Brand<T, Name extends string> = T & { readonly [brand]: Name };
