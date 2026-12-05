package com.octane.appmodule

import android.content.Context
import android.content.SharedPreferences

/** Reglages propres au module Application (coque + theme + sauvegarde). */
class AppSettings(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("octane_app", Context.MODE_PRIVATE)

    /** Noir pur AMOLED : fond #000000 au lieu du gris sombre. */
    var amoled: Boolean
        get() = prefs.getBoolean("amoled", true)
        set(v) = prefs.edit().putBoolean("amoled", v).apply()
    var notificationsEnabled: Boolean
        get() = prefs.getBoolean("notifications", true)
        set(v) = prefs.edit().putBoolean("notifications", v).apply()

    fun snapshot(): Map<String, String> = prefs.all.mapValues { it.value.toString() }
    fun restore(values: Map<String, String>) {
        val e = prefs.edit()
        values.forEach { (k, v) -> e.putBoolean(k, v.toBooleanStrictOrNull() ?: false) }
        e.apply()
    }

    fun diagnostics(): String =
        "Application : AMOLED ${if (amoled) "oui" else "non"}, notifications ${if (notificationsEnabled) "oui" else "non"}"
}

/** Journal simple de l'app, en memoire (100 dernieres lignes). Lu par le module IA. */
object OctaneLog {
    private val lines = ArrayDeque<String>()
    private const val MAX = 100

    @Synchronized
    fun add(tag: String, message: String) {
        lines.addLast("[${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.FRANCE).format(java.util.Date())}] $tag : $message")
        while (lines.size > MAX) lines.removeFirst()
    }

    @Synchronized
    fun all(): List<String> = lines.toList()
}
