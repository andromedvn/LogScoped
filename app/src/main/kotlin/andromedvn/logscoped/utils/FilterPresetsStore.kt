package andromedvn.logscoped.utils

import android.content.Context
import android.content.SharedPreferences

/**
 * A filter preset persisted in SharedPreferences.
 */
data class FilterPreset(
    val name: String,
    val minimumLevel: String,
    val exactLevels: List<String>,
    val tag: String?,
    val hiddenTags: List<String>,
    val query: String,
    val caseSensitive: Boolean,
)

/**
 * SharedPreferences-backed store of named filter presets.
 *
 * Presets are serialized with the pure [FilterPresetCodec] (hand-rolled JSON-ish) so the store is
 * JVM-testable without org.json. Insertion order is persisted under a separate key; when the store
 * is full the oldest preset is dropped. Max 12 presets.
 */
class FilterPresetsStore private constructor(
    private val prefs: SharedPreferences,
    private val maxPresets: Int = 12,
) {
    constructor(context: Context, prefsName: String = "filter_presets") :
        this(context.getSharedPreferences(prefsName, Context.MODE_PRIVATE))

    /** Test seam: inject a SharedPreferences fake without an Android Context. */
    internal constructor(prefs: SharedPreferences) : this(prefs, 12)

    companion object {
        private const val ORDER_KEY = "filter_preset_order"
        private const val PRESET_KEY_PREFIX = "filter_preset_"
    }

    fun save(name: String, preset: FilterPreset) {
        val sanitized = sanitizeName(name) ?: throw IllegalArgumentException("Invalid preset name: '$name'")
        val edited = prefs.edit()
        val order = readOrder().toMutableList()
        if (sanitized !in order) {
            if (order.size >= maxPresets) {
                val oldest = order.removeAt(0)
                edited.remove("$PRESET_KEY_PREFIX$oldest")
            }
            order.add(sanitized)
        }
        edited.putString("$PRESET_KEY_PREFIX$sanitized", FilterPresetCodec.encode(preset))
        edited.putString(ORDER_KEY, encodeOrder(order))
        edited.commit()
    }

    fun list(): List<FilterPreset> =
        readOrder().mapNotNull { name -> readPreset(name) }

    fun delete(name: String) {
        val sanitized = sanitizeName(name) ?: return
        val edited = prefs.edit()
        edited.remove("$PRESET_KEY_PREFIX$sanitized")
        val order = readOrder().filter { it != sanitized }
        edited.putString(ORDER_KEY, encodeOrder(order))
        edited.commit()
    }

    private fun readPreset(name: String): FilterPreset? =
        FilterPresetCodec.decode(prefs.getString("$PRESET_KEY_PREFIX$name", "").orEmpty())

    private fun readOrder(): List<String> =
        prefs.getString(ORDER_KEY, "")?.let { FilterPresetCodec.parseStringArray(it) } ?: emptyList()

    /** Sanitize a user-facing preset name: trim, drop control chars, cap at 40 chars. */
    fun sanitizeName(name: String): String? {
        val cleaned = name.trim().filter { it > '\u001f' && it != '\u007f' }.take(40)
        return if (cleaned.isEmpty()) null else cleaned
    }

    private fun encodeOrder(order: List<String>): String = buildString {
        append('[')
        order.forEachIndexed { i, name ->
            if (i > 0) append(',')
            append(appendJsonString(name))
        }
        append(']')
    }

    private fun decodeOrder(json: String): List<String> {
        return try {
            FilterPresetCodec.parseStringArray(json) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun appendJsonString(value: String) = buildString {
        append('"')
        for (c in value) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (c.code <= 0x1F) append("\\u%04X".format(c.code)) else append(c)
            }
        }
        append('"')
    }
}
