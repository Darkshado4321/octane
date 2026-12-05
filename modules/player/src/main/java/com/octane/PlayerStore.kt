package com.octane.player

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

/** Reglages propres au module Lecteur. */
class PlayerSettings(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("octane_player", Context.MODE_PRIVATE)

    /** Marquer comme vu a ce pourcentage. */
    var watchedAtPercent: Int
        get() = prefs.getInt("watched_at", 85).coerceIn(50, 100)
        set(v) = prefs.edit().putInt("watched_at", v.coerceIn(50, 100)).apply()
    var defaultSpeed: Float
        get() = prefs.getFloat("default_speed", 1.0f).coerceIn(0.25f, 4f)
        set(v) = prefs.edit().putFloat("default_speed", v.coerceIn(0.25f, 4f)).apply()
    var doubleTapSeconds: Int
        get() = prefs.getInt("double_tap_seconds", 10).coerceIn(5, 30)
        set(v) = prefs.edit().putInt("double_tap_seconds", v.coerceIn(5, 30)).apply()
    var autoplayNext: Boolean
        get() = prefs.getBoolean("autoplay_next", false)
        set(v) = prefs.edit().putBoolean("autoplay_next", v).apply()

    fun snapshot(): Map<String, String> = prefs.all.mapValues { it.value.toString() }
    fun restore(values: Map<String, String>) {
        val e = prefs.edit()
        values.forEach { (k, v) ->
            when (k) {
                "watched_at", "double_tap_seconds" -> e.putInt(k, v.toIntOrNull() ?: 85)
                "default_speed" -> e.putFloat(k, v.toFloatOrNull() ?: 1f)
                "autoplay_next" -> e.putBoolean(k, v.toBooleanStrictOrNull() ?: false)
                else -> e.putString(k, v)
            }
        }
        e.apply()
    }

    fun diagnostics(): String =
        "Lecteur : vu a $watchedAtPercent %, vitesse par defaut ${defaultSpeed}x, double-tap $doubleTapSeconds s"
}

/**
 * Reprise de lecture + historique + "vu".
 * Stocke par video : position en ms, pourcentage vu, date.
 */
class PlaybackStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("octane_player_progress", Context.MODE_PRIVATE)

    data class Progress(val positionMs: Long, val percent: Int, val watched: Boolean, val updatedMs: Long)

    fun save(videoId: String, positionMs: Long, durationMs: Long, watchedAtPercent: Int) {
        val percent = if (durationMs > 0) (positionMs * 100 / durationMs).toInt().coerceIn(0, 100) else 0
        val obj = JSONObject().apply {
            put("positionMs", positionMs)
            put("percent", percent)
            put("watched", percent >= watchedAtPercent)
            put("updatedMs", System.currentTimeMillis())
        }
        prefs.edit().putString("p_$videoId", obj.toString()).apply()
    }

    fun get(videoId: String): Progress? {
        val raw = prefs.getString("p_$videoId", null) ?: return null
        return runCatching {
            val o = JSONObject(raw)
            Progress(
                o.getLong("positionMs"), o.getInt("percent"),
                o.getBoolean("watched"), o.getLong("updatedMs"),
            )
        }.getOrNull()
    }

    fun isWatched(videoId: String): Boolean = get(videoId)?.watched == true

    /** Videos avec une reprise, les plus recentes d'abord. */
    fun resumeList(): List<Pair<String, Progress>> {
        return prefs.all.entries
            .filter { it.key.startsWith("p_") && it.value is String }
            .mapNotNull { (k, v) ->
                runCatching {
                    val o = JSONObject(v as String)
                    k.removePrefix("p_") to Progress(
                        o.getLong("positionMs"), o.getInt("percent"),
                        o.getBoolean("watched"), o.getLong("updatedMs"),
                    )
                }.getOrNull()
            }
            .filter { it.second.percent in 1..99 }
            .sortedByDescending { it.second.updatedMs }
    }

    fun clear(videoId: String) {
        prefs.edit().remove("p_$videoId").apply()
    }
}
