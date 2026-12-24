package andromedvn.logscoped.ui

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TourStepsTest {
    @Test
    fun `tour has nine steps ending on settings gear`() {
        assertEquals(9, LogScopedTourSteps.steps.size)
        assertEquals("settingsGear", LogScopedTourSteps.steps.last().id)
        assertTrue(LogScopedTourSteps.steps.last().transitionKey != null)
    }

    @Test
    fun `tour copy uses plain wording without dashes hype or buffers`() {
        val banned = listOf(
            "seamlessly", "effortlessly", "unlock", "journey",
            "dashcam", "whiteboard", "watchdog", "held",
            "receipt", "deterministic", "evidence console",
            "saved forever", "buffers",
        )
        LogScopedTourSteps.steps.forEach { step ->
            assertTrue(step.copy.isNotBlank())
            assertFalse(step.copy.contains('\u2014') || step.copy.contains('\u2013'))
            banned.forEach { word ->
                assertFalse(step.copy.lowercase().contains(word), "Step ${step.id} used banned word: $word")
            }
        }
    }

    @Test
    fun `every transition key matches its target key`() {
        LogScopedTourSteps.steps.filter { it.transitionKey != null }.forEach { step ->
            assertEquals(step.targetKey, step.transitionKey)
        }
    }
}
