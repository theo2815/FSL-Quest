package ph.fslquest.signcheck

// The checker's words, named after the website's (web/src/lib/signcheck/signchecker.ts, NFR-36).
enum class CheckState { LOADING, READY, HANDS_SEEN }

enum class CannotSeeReason { NO_HAND, PARTLY_OUT, TOO_DARK, TOO_FAR }

enum class MissHint { MORE_LIGHT, MOVE_CLOSER_OR_FARTHER, SIGN_SLOWER, MAKE_THE_MOVE }

enum class CheckerFailure { LOAD, TOO_OLD, STOPPED, REFUSED, BLOCKED, MISSING, IN_USE }

// No field names another sign, and none holds a score, a picture or a hand point (FR-41, FR-52).
sealed interface CheckAnswer {
    data object Matched : CheckAnswer
    data class NotMatched(val hint: MissHint) : CheckAnswer
    data class CannotSee(val reason: CannotSeeReason) : CheckAnswer
}

class CheckerError(val failure: CheckerFailure) : Exception(failure.name)
