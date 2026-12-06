package ph.fslquest.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ph.fslquest.core.engine.Activity

@Serializable
enum class TriesAction {
    @SerialName("try-again") TRY_AGAIN,
    @SerialName("replay-demo-then-3-more") REPLAY_DEMO_THEN_3_MORE,
    @SerialName("only-skip") ONLY_SKIP,
    @SerialName("not-passed-next-item") NOT_PASSED_NEXT_ITEM,
}

/** FR-44, FR-51: what follows a camera try that did not pass, the website's core/tries.ts. A try the camera could not see
 *  is not a miss (canSee false). Skip for now stays on every camera step. Examples: shared/rules/tries.json. */
fun triesAction(activity: Activity, misses: Int, canSee: Boolean, n: Numbers): TriesAction {
    val count = misses + if (canSee) 1 else 0
    if (activity == Activity.FINAL) return if (count >= n.tries.base) TriesAction.NOT_PASSED_NEXT_ITEM else TriesAction.TRY_AGAIN
    if (count >= n.tries.base + n.tries.more) return TriesAction.ONLY_SKIP
    return if (count == n.tries.base && n.tries.demoReplay) TriesAction.REPLAY_DEMO_THEN_3_MORE else TriesAction.TRY_AGAIN
}
