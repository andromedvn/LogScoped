package andromedvn.logscope.dev

/**
 * Rules for the developer-only access simulation used to re-check the
 * Capture access screen without granting any real permission.
 *
 * The simulation never touches the device permission state: it only changes
 * which state the screen renders so the owner can inspect every state.
 */
object AccessSimulationPolicy {
    const val INITIAL_VIEW = "needed"
    const val BANNER = "Simulation only · no permission was changed"

    private val VIEWS = setOf("needed", "granted", "adb")

    /** Unknown views fall back to the truthful "permission still needed" state. */
    fun normalize(view: String): String = if (view in VIEWS) view else INITIAL_VIEW

    fun isPreviewable(view: String): Boolean = view in VIEWS

    fun banner(): String = BANNER

    fun banner(view: String): String = BANNER
}
