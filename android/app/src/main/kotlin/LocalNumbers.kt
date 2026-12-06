package ph.fslquest.app

import androidx.compose.runtime.staticCompositionLocalOf
import ph.fslquest.core.Numbers

/** The numbers of shared/rules/numbers.json for a screen (F-030): App.kt provides the container's, the gallery the asset file's. */
val LocalNumbers = staticCompositionLocalOf<Numbers> { error("LocalNumbers is missing") }
