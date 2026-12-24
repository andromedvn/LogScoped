package andromedvn.logscoped.ui

import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OnboardingCopyTest {
    @Test
    fun `onboarding and core ui strings avoid dashes hype and metaphor wording`() {
        val banned = listOf(
            "seamlessly", "effortlessly", "unlock", "journey",
            "dashcam", "whiteboard", "watchdog",
            "receipt", "deterministic", "evidence console",
            "saved forever",
        )
        val targets = listOf(
            File("src/main/kotlin/andromedvn/logscoped/ui/OnboardingScreen.kt"),
            File("src/main/kotlin/andromedvn/logscoped/ui/TourSteps.kt"),
            File("src/main/kotlin/andromedvn/logscoped/ui/SettingsScreen.kt"),
            File("src/main/kotlin/andromedvn/logscoped/ui/AccessScreen.kt"),
            File("src/main/kotlin/andromedvn/logscoped/ui/DevSettingsScreen.kt"),
            File("src/main/kotlin/andromedvn/logscoped/ui/IncidentsScreen.kt"),
            File("src/main/kotlin/andromedvn/logscoped/ui/RecordingsScreen.kt"),
            File("src/main/kotlin/andromedvn/logscoped/CrashRecoveryActivity.kt"),
        )
        targets.forEach { file ->
            assertTrue(file.exists(), "Missing expected file: ${file.path}")
            val text = file.readText()
            assertFalse(text.contains('\u2014') || text.contains('\u2013'), "Dash character in ${file.name}")
            val lower = text.lowercase()
            banned.forEach { word ->
                assertFalse(lower.contains("\"$word") || lower.contains(" $word "), "Banned word '$word' in ${file.name}")
            }
        }
    }
}
