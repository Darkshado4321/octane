package com.octane.library

import android.content.ContentUris
import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.octane.contract.VideoItem
import org.json.JSONArray
import org.json.JSONObject

/** Reglages propres au module Bibliotheque. */
class LibrarySettings(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("octane_library", Context.MODE_PRIVATE)

    /** URI SAF du dossier choisi par l'utilisateur (vide = tout MediaStore). */
    var folderUri: String
        get() = prefs.getString("folder_uri", "") ?: ""
        set(v) = prefs.edit().putString("folder_uri", v).apply()

    fun snapshot(): Map<String, String> = prefs.all.mapValues { it.value.toString() }
    fun restore(values: Map<String, String>) {
        val e = prefs.edit()
        values.forEach { (k, v) -> e.putString(k, v) }
        e.apply()
    }

    fun diagnostics(): String =
        "Bibliotheque : dossier=${if (folderUri.isBlank()) "tout l'appareil (MediaStore)" else folderUri}"
}

private val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "avi", "mov", "m4v", "3gp", "ts", "flv", "wmv")

/**
 * Bibliotheque : scan MediaStore (videos de l'appareil) + dossier SAF choisi.
 * Recherche locale par titre. Historique dans le module Lecteur.
 */
class LibraryStore(private val context: Context) {
    val settings = LibrarySettings(context)

    fun scanVideos(): List<VideoItem> {
        val found = linkedMapOf<String, VideoItem>()
        scanMediaStore().forEach { found[it.id] = it }
        val folder = settings.folderUri
        if (folder.isNotBlank()) {
            runCatching { scanSafFolder(Uri.parse(folder)) }.getOrNull()
                ?.forEach { found[it.id] = it }
        }
        return found.values.sortedByDescending { it.dateAjoutMs }
    }

    fun search(query: String): List<VideoItem> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return scanVideos()
        return scanVideos().filter { it.titre.lowercase().contains(q) }
    }

    private fun scanMediaStore(): List<VideoItem> {
        val out = mutableListOf<VideoItem>()
        val uri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.DATE_ADDED,
        )
        runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val itemUri = ContentUris.withAppendedId(uri, id).toString()
                    out.add(
                        VideoItem(
                            id = "ms_$id", titre = name, uri = itemUri,
                            dureeMs = cursor.getLong(durCol),
                            tailleOctets = cursor.getLong(sizeCol),
                            dateAjoutMs = cursor.getLong(dateCol) * 1000,
                        ),
                    )
                }
            }
        }
        return out
    }

    /** Liste les videos d'un dossier SAF (un niveau, sans recursion profonde). */
    private fun scanSafFolder(treeUri: Uri): List<VideoItem> {
        val out = mutableListOf<VideoItem>()
        val docId = DocumentsContract.getTreeDocumentId(treeUri)
        val childrenUri = DocumentsContract.buildChildDocumentsUri(
            treeUri.authority, docId,
        )
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
        )
        context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_SIZE)
            val dateCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameCol) ?: continue
                val mime = cursor.getString(mimeCol) ?: ""
                val ext = name.substringAfterLast(".", "").lowercase()
                if (mime.startsWith("video/") || ext in VIDEO_EXTENSIONS) {
                    val docUri = DocumentsContract.buildDocumentUri(
                        treeUri.authority, cursor.getString(idCol),
                    )
                    out.add(
                        VideoItem(
                            id = "saf_${cursor.getString(idCol).hashCode()}",
                            titre = name, uri = docUri.toString(),
                            tailleOctets = cursor.getLong(sizeCol),
                            dateAjoutMs = cursor.getLong(dateCol),
                        ),
                    )
                }
            }
        }
        return out
    }

    companion object {
        fun formatDuration(ms: Long): String {
            if (ms <= 0) return "--:--"
            val totalSec = ms / 1000
            val h = totalSec / 3600
            val m = (totalSec % 3600) / 60
            val s = totalSec % 60
            return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
        }

        fun formatSize(bytes: Long): String = when {
            bytes <= 0 -> ""
            bytes < 1024 * 1024 -> "%d Ko".format(bytes / 1024)
            bytes < 1024 * 1024 * 1024 -> "%.1f Mo".format(bytes / 1024.0 / 1024.0)
            else -> "%.2f Go".format(bytes / 1024.0 / 1024.0 / 1024.0)
        }
    }
}

/** Petit historique local (titres recemment lus), stocke en JSON dans les prefs du module. */
class RecentStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("octane_library_recent", Context.MODE_PRIVATE)

    fun add(video: VideoItem) {
        val list = get().filter { it.id != video.id }.toMutableList()
        list.add(0, video)
        save(list.take(20))
    }

    fun get(): List<VideoItem> {
        return try {
            val arr = JSONArray(prefs.getString("recent", "[]"))
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                VideoItem(
                    id = o.getString("id"), titre = o.getString("titre"),
                    uri = o.getString("uri"), dureeMs = o.optLong("dureeMs"),
                    tailleOctets = o.optLong("tailleOctets"),
                    dateAjoutMs = o.optLong("dateAjoutMs"),
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun save(list: List<VideoItem>) {
        val arr = JSONArray()
        list.forEach { v ->
            arr.put(JSONObject().apply {
                put("id", v.id); put("titre", v.titre); put("uri", v.uri)
                put("dureeMs", v.dureeMs); put("tailleOctets", v.tailleOctets)
                put("dateAjoutMs", v.dateAjoutMs)
            })
        }
        prefs.edit().putString("recent", arr.toString()).apply()
    }
}
