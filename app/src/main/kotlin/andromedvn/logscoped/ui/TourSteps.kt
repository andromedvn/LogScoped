package andromedvn.logscoped.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect

data class TourStep(
    val id: String,
    val screen: String,
    val copy: String,
    val targetKey: String,
    val transitionKey: String? = null,
    val cardAtTop: Boolean = false,
)

object LogScopedTourSteps {
    const val SCREEN_APPS = "APPS"
    const val SCREEN_FEED = "FEED"

    val steps = listOf(
        TourStep(
            id = "accessPill",
            screen = SCREEN_APPS,
            targetKey = "accessPill",
            copy = "This badge shows how Log Scoped reads logs right now: Shizuku or ADB. Tap it anytime to check access or switch methods.",
        ),
        TourStep(
            id = "filterPills",
            screen = SCREEN_APPS,
            targetKey = "filterPills",
            cardAtTop = false,
            copy = "Filter the list by All, User, or System apps. Tap Live to open the combined stream for the whole phone.",
        ),
        TourStep(
            id = "bottomDock",
            screen = SCREEN_APPS,
            targetKey = "bottomDock",
            cardAtTop = true,
            copy = "Incidents keeps crashes and ANRs automatically. Saved keeps saved logs and recordings you stopped.",
        ),
        TourStep(
            id = "firstApp",
            screen = SCREEN_APPS,
            targetKey = "firstApp",
            transitionKey = "firstApp",
            copy = "Tap this app to open its logs.",
        ),
        TourStep(
            id = "statusCard",
            screen = SCREEN_FEED,
            targetKey = "statusCard",
            copy = "Shows recent log lines kept in memory, or the file size while recording. Tap any line below for full details.",
        ),
        TourStep(
            id = "bottomConsole",
            screen = SCREEN_FEED,
            targetKey = "bottomConsole",
            cardAtTop = true,
            copy = "Level pills, Filter, search, copy, and pause stay down under your thumb. Tap Filter for tags and case matching.",
        ),
        TourStep(
            id = "saveRecordRow",
            screen = SCREEN_FEED,
            targetKey = "saveRecordRow",
            cardAtTop = true,
            copy = "Save logs keeps what is already in memory. Record keeps writing new lines to a file until you tap Stop.",
        ),
        TourStep(
            id = "backBtn",
            screen = SCREEN_FEED,
            targetKey = "backBtn",
            transitionKey = "backBtn",
            copy = "Tap Back to return to Apps.",
        ),
        TourStep(
            id = "settingsGear",
            screen = SCREEN_APPS,
            targetKey = "settingsGear",
            transitionKey = "settingsGear",
            copy = "Tap here to open Settings for colors, background capture, memory limit, max recording size, and notifications.",
        ),
    )
}

@Stable
class TourRegistry {
    var bounds by mutableStateOf<Map<String, Rect>>(emptyMap())
        private set

    fun register(key: String, rect: Rect) {
        if (!rect.isEmpty && bounds[key] != rect) bounds = bounds + (key to rect)
    }
}

val AppTourRegistry = TourRegistry()

object AppTourState {
    var active by mutableStateOf(false)
    var stepIndex by mutableIntStateOf(0)

    val current: TourStep?
        get() = if (active) LogScopedTourSteps.steps.getOrNull(stepIndex) else null

    fun start() {
        active = true
        stepIndex = 0
    }

    fun end() {
        active = false
        stepIndex = 0
    }
}
