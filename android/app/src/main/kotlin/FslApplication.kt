package ph.fslquest.app

import android.app.Application
import android.content.Context
import android.util.Log
import java.util.Locale
import ph.fslquest.core.BuildKind
import ph.fslquest.data.RulesLoader
import ph.fslquest.signcheck.AndroidChecker

/** Holds the one [AppContainer]. Lazy, so a test or a gallery run never opens a database it does not use. */
class FslApplication : Application() {
    private val kind = BuildKind.valueOf(BuildConfig.KIND.uppercase())

    val container by lazy {
        AppContainer(
            this,
            kind,
            checker = { phoneChecker(this, kind) },
        )
    }
}

/** The real checker. A dev or study build prints the speed of each camera step, for the owner's phone check (OS-5): two
 *  numbers, never stored or sent. */
internal fun phoneChecker(context: Context, kind: BuildKind) = AndroidChecker(
    { context },
    RulesLoader.numbersFromAssets(context.assets).signCheck,
    stats = if (kind == BuildKind.NORMAL) null
    else { readyMs, fps -> Log.i("FSLQ-STATS", String.format(Locale.ROOT, "ready_ms=%d fps=%.1f", readyMs, fps)) },
)
