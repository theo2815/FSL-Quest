package ph.fslquest.core

// core never reads the clock or makes a random number: both are handed in (code-structure.md § 3).

/** The time now, as an ISO instant such as 2026-12-05T09:00:00.000Z. */
fun interface Clock {
    fun now(): String
}

/** A random whole number from 0 up to, not including, maxExclusive. */
interface Rng {
    fun int(maxExclusive: Int): Int
}
