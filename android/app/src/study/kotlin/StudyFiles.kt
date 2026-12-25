package ph.fslquest.app

// Test mode's names on the phone (S3-30, FR-129). They are no words of a screen, so they sit outside `features/`, where
// tools/rawtext.py allows only text.t(TextKeys...).

/** Written in every counts file, and what tools/no_samples.py looks for in a build that must not hold test mode. */
const val STUDY_ONLY = "FSLQ-STUDY-ONLY"

/** The running counts, in the app's private folder. */
const val COUNTS_FILE = "accuracy-counts.json"

/** A saved file of [day] (2026-12-25); [copy] counts from 1. */
fun savedFileName(day: String, copy: Int) = if (copy == 1) "accuracy-$day.json" else "accuracy-$day-$copy.json"
