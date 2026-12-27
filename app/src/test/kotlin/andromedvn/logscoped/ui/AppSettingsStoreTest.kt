package andromedvn.logscoped.ui

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppSettingsStoreTest {
    private fun memoryStore(): AppSettingsStore {
        val bools = mutableMapOf<String, Boolean>()
        val strings = mutableMapOf<String, String>()
        val ints = mutableMapOf<String, Int>()
        return AppSettingsStore(
            reader = { k, d -> bools[k] ?: d },
            writer = { k, v -> bools[k] = v },
            stringReader = { k, d -> strings[k] ?: d },
            stringWriter = { k, v -> strings[k] = v },
            intReader = { k, d -> ints[k] ?: d },
            intWriter = { k, v -> ints[k] = v },
        )
    }

    @Test
    fun `defaults match locked spec`() {
        val store = memoryStore()
        assertFalse(store.includeDeviceInfo())
        assertEquals("#FF8000", store.seedHex())
        assertEquals(AppSettingsStore.MODE_STATIC, store.themeMode())
        assertEquals(AppSettingsStore.BG_ALWAYS_ON, store.backgroundMode())
        assertTrue(store.pauseOnLowBattery())
        assertEquals(2_000, store.bufferSize())
        assertEquals(64, store.maxRecordingMiB())
        assertTrue(store.crashNotifications())
        assertFalse(store.hasSeenOnboarding())
        assertFalse(store.hasSeenTour())
        assertFalse(store.showPidTid())
        assertFalse(store.verboseDiagnostics())
    }

    @Test
    fun `valid settings persist and invalid values are ignored`() {
        val store = memoryStore()
        store.setSeedHex("#9b5de5")
        store.setSeedHex("not-a-hex")
        store.setBufferSize(5_000)
        store.setBufferSize(999)
        store.setMaxRecordingMiB(128)
        store.setMaxRecordingMiB(999)
        store.setBackgroundMode(AppSettingsStore.BG_WHILE_OPEN)
        store.setHasSeenOnboarding(true)
        store.setHasSeenTour(true)
        store.setShowPidTid(true)
        assertEquals("#9B5DE5", store.seedHex())
        assertEquals(5_000, store.bufferSize())
        assertEquals(128, store.maxRecordingMiB())
        assertEquals(AppSettingsStore.BG_WHILE_OPEN, store.backgroundMode())
        assertTrue(store.hasSeenOnboarding())
        assertTrue(store.hasSeenTour())
        assertTrue(store.showPidTid())
    }

    @Test
    fun `access backend defaults to shizuku and only valid values persist`() {
        val store = memoryStore()
        assertEquals("shizuku", store.accessBackend())
        store.setAccessBackend("adb")
        assertEquals("adb", store.accessBackend())
        store.setAccessBackend("unknown")
        assertEquals("adb", store.accessBackend())
    }

    @Test
    fun `saved files order defaults to newest and only valid values persist`() {
        val store = memoryStore()
        assertEquals("newest", store.savedSortOrder())
        store.setSavedSortOrder("oldest")
        assertEquals("oldest", store.savedSortOrder())
        store.setSavedSortOrder("largest")
        assertEquals("largest", store.savedSortOrder())
        store.setSavedSortOrder("alphabetical")
        assertEquals("largest", store.savedSortOrder())
    }
}
