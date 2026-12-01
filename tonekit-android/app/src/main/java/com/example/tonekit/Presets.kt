package com.example.tonekit

import android.content.SharedPreferences

/**
 * Küçük, özgün preset kütüphanesi. Değerler SharedPreferences içinde tutulur;
 * böylece hem Android efekti hem C++ çekirdeği aynı ayarları görür.
 */
object Presets {
    const val AUTO_KEY = "bt_auto"
    const val MAP_KEY = "bt_map"
    const val DEFAULT_KEY = "bt_default"
    const val SNAPSHOT_KEY = "bt_snapshot"
    const val LAST_KEY = "bt_last"
    const val CURRENT_KEY = "preset_current"
    const val ACTION_CHANGED = "com.example.tonekit.PREFS_CHANGED"

    private const val CUSTOM_PREFIX = "custom_"

    data class Values(
        val pre: Int = 0,
        val eq: IntArray = intArrayOf(0, 0, 0, 0, 0),
        val bass: Int = 0,
        val treble: Int = 0,
        val width: Int = 100,
        val comp: Int = 0,
        val rev: Int = 0,
    )

    val names: List<String> = listOf("Dengeli", "Bas güçlü", "Vokal", "Yolculuk", "Gece", "Kulaklık")
    val customNames: List<String> = listOf("Özel 1", "Özel 2", "Özel 3")
    val allNames: List<String> get() = names + customNames

    private val values: Map<String, Values> = linkedMapOf(
        "Dengeli" to Values(),
        "Bas güçlü" to Values(pre = 1, eq = intArrayOf(4, 2, 0, -1, 0), bass = 45, treble = 10, width = 110, comp = 20),
        "Vokal" to Values(eq = intArrayOf(-2, 0, 3, 2, 0), bass = 5, treble = 15, width = 105, comp = 25, rev = 8),
        "Yolculuk" to Values(eq = intArrayOf(3, 1, 0, 2, 3), bass = 30, treble = 25, width = 140, comp = 30, rev = 5),
        "Gece" to Values(eq = intArrayOf(-3, 0, 1, 2, 1), bass = 10, treble = 5, comp = 55, rev = 0),
        "Kulaklık" to Values(eq = intArrayOf(1, 0, 0, 0, -1), bass = 20, treble = 20, width = 125, comp = 15, rev = 3),
    )

    private val keys = listOf("pre", "b0", "b1", "b2", "b3", "b4", "bass", "treble", "width", "comp", "rev")

    fun get(prefs: SharedPreferences, name: String): Values {
        val slot = customNames.indexOf(name)
        if (slot >= 0) {
            val raw = prefs.getString("$CUSTOM_PREFIX${slot + 1}", null) ?: return values.getValue("Dengeli")
            return fromMap(decodeValues(raw))
        }
        return values[name] ?: values.getValue("Dengeli")
    }

    private fun fromMap(m: Map<String, Int>) = Values(
        pre = m["pre"] ?: 0,
        eq = intArrayOf(m["b0"] ?: 0, m["b1"] ?: 0, m["b2"] ?: 0, m["b3"] ?: 0, m["b4"] ?: 0),
        bass = m["bass"] ?: 0,
        treble = m["treble"] ?: 0,
        width = m["width"] ?: 100,
        comp = m["comp"] ?: 0,
        rev = m["rev"] ?: 0,
    )

    fun write(prefs: SharedPreferences, name: String) {
        val v = get(prefs, name)
        prefs.edit().apply {
            putInt("pre", v.pre)
            v.eq.forEachIndexed { i, g -> putInt("b$i", g) }
            putInt("bass", v.bass)
            putInt("treble", v.treble)
            putInt("width", v.width)
            putInt("comp", v.comp)
            putInt("rev", v.rev)
            putString(CURRENT_KEY, name)
        }.apply()
    }

    fun saveCustom(prefs: SharedPreferences, number: Int) {
        prefs.edit().putString("$CUSTOM_PREFIX$number", snapshot(prefs)).apply()
    }

    fun hasCustom(prefs: SharedPreferences, number: Int) = prefs.contains("$CUSTOM_PREFIX$number")

    fun snapshot(prefs: SharedPreferences): String =
        keys.joinToString(";") { k -> "$k=${prefs.getInt(k, defaultFor(k))}" }

    fun restore(prefs: SharedPreferences, encoded: String) {
        val editor = prefs.edit()
        decodeValues(encoded).forEach { (k, v) -> editor.putInt(k, v) }
        editor.apply()
    }

    private fun defaultFor(k: String) = if (k == "width") 100 else 0

    private fun decodeValues(encoded: String): Map<String, Int> =
        encoded.split(';').mapNotNull { part ->
            val p = part.split('=', limit = 2)
            val v = p.getOrNull(1)?.toIntOrNull() ?: return@mapNotNull null
            p[0] to v
        }.toMap()

    fun decodeMap(raw: String): Map<String, String> =
        raw.split(';').mapNotNull { part ->
            val p = part.split('=', limit = 2)
            if (p.size == 2 && p[0].isNotBlank() && p[1].isNotBlank()) p[0] to p[1] else null
        }.toMap()

    fun encodeMap(map: Map<String, String>): String =
        map.entries.joinToString(";") { "${it.key}=${it.value}" }

    fun setDevicePreset(prefs: SharedPreferences, address: String, preset: String?) {
        val map = decodeMap(prefs.getString(MAP_KEY, "").orEmpty()).toMutableMap()
        if (preset == null) map.remove(address) else map[address] = preset
        prefs.edit().putString(MAP_KEY, encodeMap(map)).apply()
    }
}
