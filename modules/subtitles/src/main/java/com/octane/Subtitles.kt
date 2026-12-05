package com.octane.subtitles

import android.content.Context
import android.content.SharedPreferences
import com.octane.contract.SubtitleCue

/** Reglages propres au module Sous-titres. */
class SubtitleSettings(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("octane_subtitles", Context.MODE_PRIVATE)

    var enabled: Boolean
        get() = prefs.getBoolean("enabled", true)
        set(v) = prefs.edit().putBoolean("enabled", v).apply()
    /** Delai en millisecondes (positif = sous-titres en retard). */
    var delayMs: Int
        get() = prefs.getInt("delay_ms", 0)
        set(v) = prefs.edit().putInt("delay_ms", v.coerceIn(-5000, 5000)).apply()
    var fontSizeSp: Int
        get() = prefs.getInt("font_size_sp", 18).coerceIn(12, 32)
        set(v) = prefs.edit().putInt("font_size_sp", v.coerceIn(12, 32)).apply()
    var colorName: String
        get() = prefs.getString("color", "Blanc") ?: "Blanc"
        set(v) = prefs.edit().putString("color", v).apply()

    fun snapshot(): Map<String, String> = prefs.all.mapValues { it.value.toString() }
    fun restore(values: Map<String, String>) {
        val e = prefs.edit()
        values.forEach { (k, v) ->
            when (k) {
                "enabled" -> e.putBoolean(k, v.toBooleanStrictOrNull() ?: true)
                "delay_ms", "font_size_sp" -> e.putInt(k, v.toIntOrNull() ?: 0)
                else -> e.putString(k, v)
            }
        }
        e.apply()
    }

    fun diagnostics(): String =
        "Sous-titres : ${if (enabled) "actives" else "desactivees"}, delai=$delayMs ms, taille=$fontSizeSp sp"
}

/** Parser SRT / VTT / ASS. Aucune dependance externe. */
object SubtitleParser {
    fun parse(text: String, fileName: String): List<SubtitleCue> {
        return when {
            fileName.endsWith(".ass", ignoreCase = true) ||
                fileName.endsWith(".ssa", ignoreCase = true) -> parseAss(text)
            fileName.endsWith(".vtt", ignoreCase = true) -> parseSrtLike(text, isVtt = true)
            else -> parseSrtLike(text, isVtt = false)
        }
    }

    private fun parseSrtLike(text: String, isVtt: Boolean): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val blocks = text.replace("\r\n", "\n").split("\n\n")
        val timeRegex = Regex("""(\d+):(\d+):(\d+)[,.](\d+)\s*-->\s*(\d+):(\d+):(\d+)[,.](\d+)""")
        for (block in blocks) {
            val lines = block.lines().filter { it.isNotBlank() }
            if (lines.isEmpty()) continue
            val timeLine = lines.firstOrNull { timeRegex.containsMatchIn(it) } ?: continue
            val m = timeRegex.find(timeLine) ?: continue
            val g = m.groupValues
            val start = toMs(g[1], g[2], g[3], g[4])
            val end = toMs(g[5], g[6], g[7], g[8])
            val textLines = lines.dropWhile { !timeRegex.containsMatchIn(it) }.drop(1)
            val clean = textLines.joinToString("\n")
                .replace(Regex("<[^>]+>"), "")
                .replace(Regex("\\{[^}]*\\}"), "")
                .trim()
            if (clean.isNotEmpty()) cues.add(SubtitleCue(start, end, clean))
        }
        return cues.sortedBy { it.debutMs }
    }

    private fun parseAss(text: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        // Format : Dialogue: 0,0:00:01.00,0:00:04.00,Style,...,0,0,0,,Texte
        for (raw in text.lines()) {
            val line = raw.trim()
            if (!line.startsWith("Dialogue:")) continue
            val body = line.removePrefix("Dialogue:").trim()
            val parts = body.split(",", limit = 10)
            if (parts.size < 10) continue
            val start = parseAssTime(parts[1].trim()) ?: continue
            val end = parseAssTime(parts[2].trim()) ?: continue
            val txt = parts[9]
                .replace(Regex("\\{[^}]*\\}"), "")
                .replace("\\N", "\n")
                .trim()
            if (txt.isNotEmpty()) cues.add(SubtitleCue(start, end, txt))
        }
        return cues.sortedBy { it.debutMs }
    }

    private fun parseAssTime(s: String): Long? {
        // h:mm:ss.cc
        val m = Regex("""(\d+):(\d+):(\d+)[.](\d+)""").find(s) ?: return null
        val g = m.groupValues
        return toMs(g[1], g[2], g[3], g[4].padEnd(3, '0').take(3))
    }

    private fun toMs(h: String, m: String, s: String, ms: String): Long {
        val millis = ms.padEnd(3, '0').take(3).toLongOrNull() ?: 0L
        return (h.toLongOrNull() ?: 0L) * 3_600_000 +
            (m.toLongOrNull() ?: 0L) * 60_000 +
            (s.toLongOrNull() ?: 0L) * 1_000 + millis
    }

    /** Trouve la ligne affichee a une position donnee (avec delai applique). */
    fun cueAt(cues: List<SubtitleCue>, positionMs: Long, delayMs: Int): SubtitleCue? {
        val pos = positionMs + delayMs
        return cues.firstOrNull { pos in it.debutMs until it.finMs }
    }
}
