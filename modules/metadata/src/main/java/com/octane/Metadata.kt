package com.octane.metadata

import android.content.Context
import android.content.SharedPreferences
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Reglages propres au module Donnees externes. Aucune cle en dur. */
class MetadataSettings(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("octane_metadata", Context.MODE_PRIVATE)

    /** Cle API TMDB personnelle de l'utilisateur (vide = pas de recherche en ligne). */
    var tmdbApiKey: String
        get() = prefs.getString("tmdb_api_key", "") ?: ""
        set(v) = prefs.edit().putString("tmdb_api_key", v.trim()).apply()

    fun snapshot(): Map<String, String> = prefs.all.mapValues { it.value.toString() }
    fun restore(values: Map<String, String>) {
        val e = prefs.edit()
        values.forEach { (k, v) -> e.putString(k, v) }
        e.apply()
    }

    fun diagnostics(): String =
        "Metadonnees : cle TMDB ${if (tmdbApiKey.isBlank()) "absente (recherche en ligne desactivee)" else "presente"}"
}

data class MetadataResult(
    val title: String,
    val year: String,
    val overview: String,
    val type: String, // "film" ou "serie"
)

/**
 * Recherche en ligne TMDB, avec la cle personnelle de l'utilisateur uniquement.
 * Sans cle, la recherche en ligne est refusee proprement (pas de cle en dur,
 * pas d'appel anonyme). HttpURLConnection uniquement.
 */
class MetadataClient(private val settings: MetadataSettings) {

    suspend fun searchTmdb(query: String): Result<List<MetadataResult>> {
        val key = settings.tmdbApiKey
        if (key.isBlank()) {
            return Result.failure(IllegalStateException("Cle API TMDB absente : entrez votre cle personnelle dans les reglages du module Metadonnees."))
        }
        return withContext(Dispatchers.IO) {
            runCatching {
                val q = URLEncoder.encode(query.trim(), "UTF-8")
                val url = "https://api.themoviedb.org/3/search/multi?api_key=$key&query=$q&language=fr-FR&page=1"
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    setRequestProperty("User-Agent", "Octane-Meta/1.0 (Android)")
                    setRequestProperty("Accept", "application/json")
                }
                val code = conn.responseCode
                if (code != 200) throw IllegalStateException("TMDB a repondu HTTP $code")
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val results = JSONObject(body).optJSONArray("results") ?: return@runCatching emptyList()
                List(minOf(results.length(), 10)) { i ->
                    val o = results.getJSONObject(i)
                    val mediaType = o.optString("media_type", "movie")
                    val title = o.optString("title").ifBlank { o.optString("name") }
                    val date = o.optString("release_date").ifBlank { o.optString("first_air_date") }
                    MetadataResult(
                        title = title.ifBlank { "Sans titre" },
                        year = date.take(4),
                        overview = o.optString("overview"),
                        type = if (mediaType == "tv") "serie" else "film",
                    )
                }
            }
        }
    }
}
