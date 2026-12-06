package ph.fslquest.data

import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

// Dates as the app shows them (AF-16, F-034, F-041): the one formatter, the website's dateWords and dateTimeWords in
// web/src/lib/data/text.svelte.ts.

private val WEEKDAYS = listOf(TextKeys.date_wd0, TextKeys.date_wd1, TextKeys.date_wd2, TextKeys.date_wd3, TextKeys.date_wd4, TextKeys.date_wd5, TextKeys.date_wd6)
private val MONTHS = listOf(
    TextKeys.date_m1, TextKeys.date_m2, TextKeys.date_m3, TextKeys.date_m4, TextKeys.date_m5, TextKeys.date_m6,
    TextKeys.date_m7, TextKeys.date_m8, TextKeys.date_m9, TextKeys.date_m10, TextKeys.date_m11, TextKeys.date_m12,
)

/**
 * A date field's value (YYYY-MM-DD) in words, "Thu, Dec 10", shown under the field (AF-16), as the website's dateWords.
 * Empty or impossible: "". Only the date itself is read, never the clock.
 */
fun Text.dateWords(value: String): String {
    // ISO_LOCAL_DATE is strict: two-digit month and day, a real day of that month.
    val date = runCatching { LocalDate.parse(value) }.getOrNull()?.takeIf { it.year >= 1000 } ?: return ""
    return t(TextKeys.date_words, Slots.wd to t(WEEKDAYS[date.dayOfWeek.value % 7]), Slots.m to t(MONTHS[date.monthValue - 1]), Slots.d to date.dayOfMonth)
}

// The website's pattern: a date, a 24-hour time below 24:00, optional seconds, and Z or an offset.
private val DATE_TIME = Regex("""\d{4}-\d{2}-\d{2}T([01]\d|2[0-3]):[0-5]\d(:[0-5]\d(\.\d+)?)?(Z|[+-]\d{2}:\d{2})""")

/**
 * A stored date-time (ISO, with Z or an offset) in words in Manila time, "Thu, Dec 10, 11:59 PM" (F-034), with a
 * no-break space before AM or PM so the time stays on one line; "" when it is not a real date-time. Manila is UTC+8
 * all year: it has no daylight time. AM and PM are English in every text language, as on the website.
 */
fun Text.dateTimeWords(iso: String): String {
    if (!DATE_TIME.matches(iso) || dateWords(iso.take(10)).isEmpty()) return ""
    val at = runCatching { OffsetDateTime.parse(iso) }.getOrNull()?.withOffsetSameInstant(ZoneOffset.ofHours(8)) ?: return ""
    val h = at.hour
    return "${dateWords(at.toLocalDate().toString())}, ${(h + 11) % 12 + 1}:${at.minute.toString().padStart(2, '0')}\u00a0${if (h < 12) "AM" else "PM"}"
}

/** A date and a time as the fields hold them (YYYY-MM-DD, HH:MM), already in Philippine time (FR-93); "" when either is not real. */
fun Text.dateTimeWords(date: String, time: String): String = dateTimeWords("${date}T$time+08:00")
