package ph.fslquest.app

/**
 * The home of the test-only login, for local runs against the local Supabase (F-345); the website's is
 * web/src/lib/remote/testlogin.ts. Only a dev build compiles this folder. tools/android_walls.py refuses the name anywhere
 * else, and tools/no_samples.py --normal refuses it in a normal APK.
 */
object TestLogin {
    /** Not const: a const is copied to where it is used, and the built file would not hold the mark. */
    @JvmField
    val MARK: String = "FSLQ-TESTLOGIN"

    class Credentials(val email: String, val password: String)

    /** Call it before signing in: stops anywhere but in a dev build. */
    fun devOnly() = check(BuildConfig.KIND == "dev") { "$MARK is only for a dev build" }
}
