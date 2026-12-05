// core never reads the clock or makes a random number: both are handed in (code-structure.md § 3).

/** The time now, as an ISO instant such as 2026-12-05T09:00:00.000Z. */
export type Clock = () => string;

/** A random whole number from 0 up to, not including, maxExclusive. */
export type Rng = { int(maxExclusive: number): number };
