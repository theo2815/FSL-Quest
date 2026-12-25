package ph.fslquest.app.features.session

import kotlinx.coroutines.CancellationException
import ph.fslquest.app.AppContainer
import ph.fslquest.core.BadgeFacts
import ph.fslquest.core.BadgeInfo
import ph.fslquest.core.Badges
import ph.fslquest.core.CARDS
import ph.fslquest.core.Content
import ph.fslquest.core.NoteEvent
import ph.fslquest.core.QuizKind
import ph.fslquest.core.Sign
import ph.fslquest.core.SignId
import ph.fslquest.core.SignKind
import ph.fslquest.core.StopKind
import ph.fslquest.core.applyNote
import ph.fslquest.core.earnedBadges
import ph.fslquest.core.engine.Activity
import ph.fslquest.core.engine.Phase
import ph.fslquest.core.engine.Plan
import ph.fslquest.core.engine.RunEvent
import ph.fslquest.core.engine.RunState
import ph.fslquest.core.engine.SavedRun
import ph.fslquest.core.engine.Step
import ph.fslquest.core.engine.advance
import ph.fslquest.core.engine.cameraItemPassed
import ph.fslquest.data.Slots
import ph.fslquest.data.Text
import ph.fslquest.data.TextKeys
import ph.fslquest.data.findSign
import ph.fslquest.ui.MatchSide

// What the lesson, Challenge and Final Quest ViewModels share (S2-24; F-022, F-187), the website's quizview.ts: a quiz
// step's screen and the badges a result earns. The rules stay in core; the run state stays in each ViewModel.

/**
 * FR-58, F-022: the badges the stored rows earn that are not stored yet, written once each at [at]. A best row's kind and
 * its camera signs come from the content and the camera list; a row whose ID the content no longer has is ignored.
 */
internal suspend fun awardBadges(c: AppContainer, camera: Set<SignId>, at: String): List<String> {
    val content = c.content
    val best = c.best.all()
    val info = buildMap {
        for (l in content.lessons.values) put(l.id.v, BadgeInfo(StopKind.LESSON, l.signs.count { it in camera }))
        for (tp in content.topics.values) put(tp.challenge.id.v, BadgeInfo(StopKind.CHALLENGE, 0))
        for (k in content.cards.values) put(k.finalQuest.id.v, BadgeInfo(StopKind.FINAL, 0))
    }
    val finals = CARDS.filter { card -> content.cards[card]?.let { best[it.finalQuest.id.v]?.completed } == true }
    val had = c.badges.all().map { it.id }.toSet()
    val fresh = earnedBadges(BadgeFacts(best, info, c.notes.all(), finals), c.numbers).filter { it !in had }
    for (id in fresh) c.badges.add(id, at)
    return fresh
}

private val BADGE_WORDS = mapOf(
    Badges.FIRST to (TextKeys.badge_first to TextKeys.badge_first_rule),
    Badges.ALPHA to (TextKeys.badge_alpha to TextKeys.badge_alpha_rule),
    Badges.PERFECT to (TextKeys.badge_perfect to TextKeys.badge_perfect_rule),
    Badges.CAMERA to (TextKeys.badge_camera to TextKeys.badge_camera_rule),
    Badges.HEALTH to (TextKeys.badge_health to TextKeys.badge_health_rule),
    Badges.QUEST to (TextKeys.badge_quest to TextKeys.badge_quest_rule),
)

/** The badges' names and rules in the text language; an ID this build does not know is left out. */
internal fun badgeWords(ids: List<String>, text: Text): List<BadgeLine> =
    ids.mapNotNull { BADGE_WORDS[it] }.map { (name, rule) -> BadgeLine(text.t(name), text.t(rule)) }

/** What the step on screen shows that the run does not keep: the option picked, and the Match board's pairs. */
internal data class Board(val step: Int, val picked: Int? = null, val chosen: SignId? = null, val pairs: List<MatchPair> = emptyList())
internal data class MatchPair(val sign: SignId, val meaning: SignId)

// shortcut: numbers.json matchPairs is 3 and the text has match.s1 to match.s3; add keys if it grows.
private val MATCH_KEYS = listOf(TextKeys.match_s1, TextKeys.match_s2, TextKeys.match_s3)

/** Two steps alike but for the signs they ask: the same kind, the same sign card, as many options or camera signs. */
private fun sameShape(a: Step, b: Step) = when (a) {
    is Step.Quiz -> b is Step.Quiz && a.item.kind == b.item.kind && a.item.options.size == b.item.options.size
    is Step.Sign -> a == b
    is Step.Camera -> b is Step.Camera && a.signs.size == b.signs.size
    Step.Note -> a == b
}

private fun signsOf(p: Plan) = p.steps.flatMap {
    when (it) {
        Step.Note -> emptyList()
        is Step.Sign -> listOf(it.sign)
        is Step.Quiz -> it.item.options + it.item.sign
        is Step.Camera -> it.signs
    }
}

/** A stored row is outside input: it is used only when it is of this version, its plan has the shape of [plan] (only the
 *  questions may differ), it names signs the content has, it answers each step once (a camera item once per sign), and a
 *  result or summary holds its result at its own step; only a Final Quest is done without a pass. Else the run starts
 *  again. */
internal fun sameRun(row: SavedRun, plan: Plan, c: Content): Boolean {
    val (p, s) = row
    return s.v == 1 && p.id == plan.id && p.activity == plan.activity && p.gateAfter == plan.gateAfter && p.steps.size == plan.steps.size &&
        p.steps.zip(plan.steps).all { (a, b) -> sameShape(a, b) } && signsOf(p).all { findSign(c, it) != null } &&
        s.answers.filter { p.steps.getOrNull(it.step) !is Step.Camera }.let { a -> a.distinctBy { it.step }.size == a.size } &&
        when (s.phase) {
            Phase.DONE -> s.result != null && (p.activity == Activity.FINAL || s.result?.passed == true) && s.index == plan.steps.size
            Phase.RESULT -> s.result != null && s.index == plan.gateAfter
            else -> true
        }
}

/** The settled quiz result leads to a camera item, not to the result screen (F-217); a Challenge under its pass mark shows
 *  its result at once (FR-30). */
internal fun cameraAfterQuiz(plan: Plan, state: RunState): Boolean {
    val gate = plan.gateAfter ?: return false
    return state.phase == Phase.RESULT && plan.steps.size > gate + 1 && (plan.activity != Activity.CHALLENGE || state.result?.passed == true)
}

internal data class CameraItemStatus(val signs: List<SignId>, val passed: Boolean, val skipped: Boolean, val notPassed: Boolean)

/** Each camera item of the run, in plan order (FR-35, FR-38). */
internal fun cameraItems(plan: Plan, state: RunState): List<CameraItemStatus> = plan.steps.withIndex().mapNotNull { (i, step) ->
    if (step !is Step.Camera) return@mapNotNull null
    val of = state.answers.filter { it.step == i }
    CameraItemStatus(step.signs, cameraItemPassed(plan, state, i), of.any { it.skipped }, of.any { it.notPassed })
}

/** Closed on the passed screen of an item's last sign: that item is over, so the run moves past it (F-234). */
internal fun pastPassedItems(plan: Plan, state: RunState, now: String): RunState {
    var at = state
    while (at.phase == Phase.CAMERA) {
        val moved = advance(plan, at, RunEvent.Next, now)
        if (moved == at) break
        at = moved
    }
    return at
}

/** A sign's photo, when it has no video; a quiz takes the one with the letter erased. */
internal fun photoOf(s: Sign, forQuiz: Boolean): String? = when {
    s.media?.video != null -> null
    forQuiz -> s.media?.quizPhoto ?: s.media?.photo
    else -> s.media?.photo
}

/** A sign is a photo when it has no video and is a still letter or has a photo (J and Z until they are filmed). */
internal fun isPhoto(s: Sign, forQuiz: Boolean): Boolean =
    s.media?.video == null && (s.kind == SignKind.STILL_LETTER || photoOf(s, forQuiz) != null)

/** The stand-in words of a draft sign that has neither a photo nor a video to show. */
internal fun standIn(s: Sign, text: Text, forQuiz: Boolean = true): String? {
    val has = if (isPhoto(s, forQuiz)) photoOf(s, forQuiz) else s.media?.video
    return if (s.draft && has == null) text.t(TextKeys.s13_standin, Slots.sign to s.meaning[text.lang.code]) else null
}

/** A quiz step's screen. */
internal sealed interface QuizScreen {
    data class Pick(val state: WatchPickState) : QuizScreen
    data class Pairs(val state: MatchState) : QuizScreen
}

/** The screen of the quiz step the run is on, or null when it is on another kind of step. */
internal fun quizView(c: Content, plan: Plan, state: RunState, board: Board, header: Header, text: Text): QuizScreen? {
    val q = (plan.steps.getOrNull(state.index) as? Step.Quiz)?.item ?: return null
    val l = text.lang.code
    fun sign(s: SignId) = c.signs.getValue(s) // the row was checked against the content when it opened
    val count = Count(plan.steps.take(state.index).count { it is Step.Quiz } + 1, plan.steps.count { it is Step.Quiz })
    val answer = state.answers.find { it.step == state.index }
    val b = board.takeIf { it.step == state.index }
    val s = sign(q.sign)
    if (q.kind == QuizKind.WATCH_PICK) {
        val right = q.options.indexOf(q.sign)
        fun mark(i: Int) = when {
            answer == null -> null
            i == right -> if (answer.right) PickMark.RIGHT else PickMark.ANSWER
            i == b?.picked -> PickMark.MISS
            else -> null
        }
        return QuizScreen.Pick(
            WatchPickState(
                header = header,
                count = count,
                options = q.options.mapIndexed { i, o -> PickOption(sign(o).meaning[l], mark(i)) },
                result = answer?.let { PickResult(it.right, s.meaning[l]) },
                box = standIn(s, text),
                photo = isPhoto(s, forQuiz = true),
                photoPath = photoOf(s, forQuiz = true),
            )
        )
    }
    // shortcut: a board reopened after a restart has lost its pairs and shows every item as the board's answer; keep the
    // pairs in the run if the pilot shows it matters (the website's same shortcut).
    fun item(o: SignId, signSide: Boolean, label: String): MatchItem {
        val p = b?.pairs?.find { (if (signSide) it.sign else it.meaning) == o }
        val mark = when {
            p != null -> if (p.sign == p.meaning) PairMark.RIGHT else PairMark.MISS
            answer != null -> if (answer.right) PairMark.RIGHT else PairMark.MISS
            else -> null
        }
        return MatchItem(label, mark, chosen = signSide && mark == null && b?.chosen == o)
    }
    return QuizScreen.Pairs(
        MatchState(
            header = header,
            count = count,
            signs = q.options.mapIndexed { i, o ->
                item(o, true, standIn(sign(o), text) ?: text.t(MATCH_KEYS[i]))
                    .copy(photo = isPhoto(sign(o), forQuiz = true), photoPath = photoOf(sign(o), forQuiz = true))
            },
            meanings = q.options.sortedBy { it.v }.map { item(it, false, sign(it).meaning[l]) },
        )
    )
}

/** What one answer changes: the run state to save, the board to show, and each sign's right or missed. */
internal class Answered(val after: RunState, val board: Board, val notes: List<Pair<SignId, Boolean>>)

/** A pick on a Watch and Pick question; null when the step is not one, is answered, or the option does not exist. */
internal fun answerPick(plan: Plan, state: RunState, index: Int, now: String): Answered? {
    val q = (plan.steps.getOrNull(state.index) as? Step.Quiz)?.item
    if (q?.kind != QuizKind.WATCH_PICK || state.answers.any { it.step == state.index }) return null
    val right = (q.options.getOrNull(index) ?: return null) == q.sign
    return Answered(advance(plan, state, RunEvent.Answer(right), now), Board(state.index, picked = index), listOf(q.sign to right))
}

/** A tap on a Match board: the board alone while pairs are left (no answer), the answer once it is full. */
internal fun answerPair(plan: Plan, state: RunState, board: Board, side: MatchSide, index: Int, now: String): Pair<Board, Answered?>? {
    val q = (plan.steps.getOrNull(state.index) as? Step.Quiz)?.item
    if (q?.kind != QuizKind.MATCH || state.answers.any { it.step == state.index }) return null
    val b = if (board.step == state.index) board else Board(state.index)
    val signSide = side == MatchSide.SIGN
    val picked = (if (signSide) q.options else q.options.sortedBy { it.v }).getOrNull(index) ?: return null
    if (b.pairs.any { (if (signSide) it.sign else it.meaning) == picked }) return null // a pair is final
    if (signSide) return b.copy(chosen = picked) to null
    val done = Board(state.index, pairs = b.pairs + MatchPair(b.chosen ?: return null, picked))
    if (done.pairs.size < q.options.size) return done to null
    // The board settles once (D5c). The engine counts a board right when every pair was right the first time, so it hears
    // each pair that missed, then every pair as matched.
    val misses = done.pairs.count { it.sign != it.meaning }
    var after = state
    for (right in List(misses) { false } + List(q.options.size) { true }) after = advance(plan, after, RunEvent.Answer(right), now)
    return done to Answered(after, done, done.pairs.map { it.sign to (it.sign == it.meaning) })
}

/** Runs [work]; false when the phone could not read or save. */
internal suspend fun tried(work: suspend () -> Unit): Boolean = try {
    work()
    true
} catch (e: CancellationException) {
    throw e
} catch (_: Exception) {
    false
}

/** A sign's note after a right or missed answer (FR-67). */
internal suspend fun noteSigns(c: AppContainer, notes: List<Pair<SignId, Boolean>>, at: String) {
    for ((sign, right) in notes) {
        val old = c.notes.all().find { it.sign == sign }
        applyNote(old, sign, if (right) NoteEvent.RIGHT else NoteEvent.MISSED, at)?.let { c.notes.save(it) }
    }
}

/** A sign's note after a camera answer (FR-58, FR-67). */
internal suspend fun noteCameraSign(c: AppContainer, sign: SignId, event: NoteEvent, at: String) {
    val old = c.notes.all().find { it.sign == sign }
    applyNote(old, sign, event, at)?.let { c.notes.save(it) }
}
