package ph.fslquest.app

import android.app.Application

/** Holds the one [AppContainer]. Lazy, so a test or a gallery run never opens a database it does not use. */
class FslApplication : Application() {
    val container by lazy { AppContainer(this) }
}
