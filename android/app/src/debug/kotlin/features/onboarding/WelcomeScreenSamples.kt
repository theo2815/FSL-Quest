package ph.fslquest.app.features.onboarding

import ph.fslquest.app.gallery.Sample
import ph.fslquest.app.gallery.Samples

/** The gallery's sample states of SCR-02 (never in a release build). */
val welcomeScreenSamples = Samples(
    "FSLQ-SAMPLE",
    listOf(
        Sample(mockup = "scr-02", leads = mapOf("onStart" to "scr-09a", "onLogin" to "scr-03")) { text, on ->
            WelcomeScreen(WelcomeState(offline = false), text, onStart = on("onStart"), onLogin = on("onLogin"))
        },
        Sample(mockup = "scr-02-offline", leads = mapOf("onStart" to "scr-09a", "onLogin" to null)) { text, on ->
            WelcomeScreen(WelcomeState(offline = true), text, onStart = on("onStart"), onLogin = on("onLogin"))
        },
    ),
)
