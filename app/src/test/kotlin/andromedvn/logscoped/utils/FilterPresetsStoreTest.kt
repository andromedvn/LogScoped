package andromedvn.logscoped.utils

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FilterPresetsStoreTest {

    private val preset = FilterPreset(
        name = "errors",
        minimumLevel = "ERROR",
        exactLevels = listOf("ERROR"),
        tag = "Sync",
        hiddenTags = listOf(),
        query = "",
        caseSensitive = false,
    )

    private fun storeWith(prefs: android.content.SharedPreferences) = FilterPresetsStore(prefs)

    @Test
    fun `save then list returns the preset`() {
        val prefs = FakeSharedPreferences()
        val store = storeWith(prefs)
        store.save("errors", preset)
        assertEquals(listOf(preset), store.list())
    }

    @Test
    fun `delete removes the preset`() {
        val prefs = FakeSharedPreferences()
        val store = storeWith(prefs)
        store.save("errors", preset)
        store.delete("errors")
        assertEquals(emptyList(), store.list())
    }

    @Test
    fun `name is sanitized trimmed control chars dropped capped at 40`() {
        val prefs = FakeSharedPreferences()
        val store = storeWith(prefs)
        assertEquals("clean", store.sanitizeName("  clean  "))
        assertEquals("nocontrol", store.sanitizeName("no\u0001\u007fcontrol"))
        val long = "a".repeat(50)
        assertEquals("a".repeat(40), store.sanitizeName(long))
        assertNull(store.sanitizeName("   "))
    }

    @Test
    fun `cap of 12 drops oldest`() {
        val prefs = FakeSharedPreferences()
        val store = storeWith(prefs)
        for (i in 1..13) {
            store.save("p$i", preset.copy(name = "p$i"))
        }
        val names = store.list().map { it.name }
        // oldest p1 dropped; p2..p13 remain (12 presets)
        assertEquals(12, names.size)
        assertEquals(listOf("p2", "p3", "p4", "p5", "p6", "p7", "p8", "p9", "p10", "p11", "p12", "p13"), names)
    }

    @Test
    fun `re-saving an existing name updates in place and does not grow`() {
        val prefs = FakeSharedPreferences()
        val store = storeWith(prefs)
        store.save("errors", preset)
        store.save("errors", preset.copy(minimumLevel = "WARN"))
        assertEquals(1, store.list().size)
        assertEquals("WARN", store.list().first().minimumLevel)
    }
}

private class FakeSharedPreferences : android.content.SharedPreferences {
    val data = mutableMapOf<String, String>()

    override fun getString(key: String, defValue: String?): String? = data[key] ?: defValue
    override fun getAll(): Map<String, Any?> = data.toMap()
    override fun contains(key: String): Boolean = data.containsKey(key)
    override fun edit(): android.content.SharedPreferences.Editor = FakeEditor(data)

    override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? =
        throw UnsupportedOperationException()
    override fun getInt(key: String, defValue: Int): Int = throw UnsupportedOperationException()
    override fun getLong(key: String, defValue: Long): Long = throw UnsupportedOperationException()
    override fun getFloat(key: String, defValue: Float): Float = throw UnsupportedOperationException()
    override fun getBoolean(key: String, defValue: Boolean): Boolean = throw UnsupportedOperationException()
    override fun registerOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {}
    override fun unregisterOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {}

    private class FakeEditor(private val data: MutableMap<String, String>) : android.content.SharedPreferences.Editor {
        override fun putString(key: String, value: String?): android.content.SharedPreferences.Editor { data[key] = value.orEmpty(); return this }
        override fun remove(key: String): android.content.SharedPreferences.Editor { data.remove(key); return this }
        override fun clear(): android.content.SharedPreferences.Editor { data.clear(); return this }
        override fun commit(): Boolean { return true }
        override fun apply() {}
        override fun putBoolean(key: String, value: Boolean): android.content.SharedPreferences.Editor = throw UnsupportedOperationException()
        override fun putFloat(key: String, value: Float): android.content.SharedPreferences.Editor = throw UnsupportedOperationException()
        override fun putInt(key: String, value: Int): android.content.SharedPreferences.Editor = throw UnsupportedOperationException()
        override fun putLong(key: String, value: Long): android.content.SharedPreferences.Editor = throw UnsupportedOperationException()
        override fun putStringSet(key: String, values: MutableSet<String>?): android.content.SharedPreferences.Editor = throw UnsupportedOperationException()
    }
}
