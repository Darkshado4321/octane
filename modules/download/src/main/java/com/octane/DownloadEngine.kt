package com.octane.download

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import java.io.File
import java.io.FileInputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/** Etat d'un telechargement. */
enum class DlStatus { EN_FILE, EN_COURS, EN_PAUSE, TERMINE, ERREUR, ANNULE }

data class DlTask(
    val id: String,
    val url: String,
    val fileName: String,
    val status: DlStatus = DlStatus.EN_FILE,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0,
    val totalBytes: Long = 0,
    val error: String? = null,
    val sha256: String? = null,
)

/** Reglages propres au module Telechargement. Fichier de prefs dedie. */
class DownloadSettings(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("octane_download", Context.MODE_PRIVATE)

    var wifiOnly: Boolean
        get() = prefs.getBoolean("wifi_only", true)
        set(v) = prefs.edit().putBoolean("wifi_only", v).apply()
    var maxParts: Int
        get() = prefs.getInt("max_parts", 8).coerceIn(1, 16)
        set(v) = prefs.edit().putInt("max_parts", v.coerceIn(1, 16)).apply()
    /** Limite en Ko/s, 0 = illimitee. */
    var speedLimitKBps: Int
        get() = prefs.getInt("speed_limit_kbps", 0).coerceAtLeast(0)
        set(v) = prefs.edit().putInt("speed_limit_kbps", v.coerceAtLeast(0)).apply()
    var subFolder: String
        get() = prefs.getString("sub_folder", "") ?: ""
        set(v) = prefs.edit().putString("sub_folder", v).apply()

    fun userAgent(): String = "Octane-DL/1.0 (Android)"

    fun snapshot(): Map<String, String> =
        prefs.all.mapValues { it.value.toString() }

    fun restore(values: Map<String, String>) {
        val e = prefs.edit()
        values.forEach { (k, v) ->
            when (k) {
                "wifi_only" -> e.putBoolean(k, v.toBooleanStrictOrNull() ?: true)
                "max_parts", "speed_limit_kbps" -> e.putInt(k, v.toIntOrNull() ?: 0)
                else -> e.putString(k, v)
            }
        }
        e.apply()
    }

    fun diagnostics(): String =
        "Telechargement : Wi-Fi seul=${if (wifiOnly) "oui" else "non"}, " +
            "parties=$maxParts, limite=${if (speedLimitKBps == 0) "illimitee" else "$speedLimitKBps Ko/s"}"
}

/**
 * Moteur de telechargement Kotlin (HttpURLConnection, plateforme uniquement).
 * Multi-parties avec reprise par partie, HLS (.m3u8), Wi-Fi seul, limite de vitesse,
 * verification SHA-256. Aucune dependance externe.
 */
class DownloadEngine(private val context: Context) {
    val settings = DownloadSettings(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val tasksPrefs: SharedPreferences =
        context.getSharedPreferences("octane_download_tasks", Context.MODE_PRIVATE)
    private val _tasks = MutableStateFlow<List<DlTask>>(loadTasks())
    val tasks: StateFlow<List<DlTask>> = _tasks.asStateFlow()
    private val jobs = mutableMapOf<String, Job>()
    private val throttleLock = Any()
    private var windowStartMs = System.currentTimeMillis()
    private var windowBytes = 0L

    fun destinationDir(): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "Downloads")
        val dir = if (settings.subFolder.isBlank()) File(base, "Octane")
        else File(File(base, "Octane"), settings.subFolder.trim())
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun isWifi(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun addDownload(url: String, fileName: String? = null, sha256: String? = null): String {
        val clean = url.trim()
        val name = fileName?.takeIf { it.isNotBlank() } ?: guessFileName(clean)
        val task = DlTask(
            id = UUID.randomUUID().toString(), url = clean, fileName = name,
            sha256 = sha256?.takeIf { it.isNotBlank() },
        )
        updateTask(task)
        saveTasks()
        start(task.id)
        return task.id
    }

    fun pause(id: String) {
        scope.launch {
            jobs.remove(id)?.cancelAndJoin()
            val t = find(id) ?: return@launch
            updateTask(t.copy(status = DlStatus.EN_PAUSE))
            saveTasks()
        }
    }

    fun resume(id: String) {
        val t = find(id) ?: return
        if (t.status == DlStatus.TERMINE) return
        updateTask(t.copy(status = DlStatus.EN_FILE, error = null))
        start(id)
    }

    fun cancel(id: String) {
        scope.launch {
            jobs.remove(id)?.cancelAndJoin()
            val t = find(id) ?: return@launch
            partFiles(t).forEach { it.delete() }
            File(destinationDir(), t.fileName).delete()
            updateTask(t.copy(status = DlStatus.ANNULE, progress = 0f, downloadedBytes = 0))
            saveTasks()
        }
    }

    fun retry(id: String) = resume(id)

    private fun start(id: String) {
        val task = find(id) ?: return
        val job = scope.launch {
            try {
                if (settings.wifiOnly && !isWifi()) {
                    updateTask(task.copy(status = DlStatus.EN_PAUSE, error = "En pause : Wi-Fi seul active, pas de Wi-Fi"))
                    saveTasks()
                    return@launch
                }
                if (task.url.endsWith(".m3u8", ignoreCase = true)) downloadHls(task)
                else downloadHttp(task)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                updateTask((find(id) ?: task).copy(status = DlStatus.ERREUR, error = e.message ?: "Erreur inconnue"))
                saveTasks()
            }
        }
        jobs[id] = job
    }

    private suspend fun downloadHttp(task: DlTask) {
        val dest = File(destinationDir(), task.fileName)
        val (length, acceptsRanges) = probe(task.url)
        val parts = if (length > 2L * 1024 * 1024 && acceptsRanges) settings.maxParts else 1
        updateTask(task.copy(status = DlStatus.EN_COURS, totalBytes = if (length > 0) length else 0))
        val downloaded = AtomicLong(countPartBytes(task, parts, length))
        if (parts == 1) {
            downloadRange(task, 0, length, 0, dest, downloaded, length)
            val part = partFile(task, 0)
            if (part.exists()) {
                if (dest.exists()) dest.delete()
                part.renameTo(dest)
            }
        } else {
            val size = length / parts
            val jobs = (0 until parts).map { i ->
                val start = i * size
                val end = if (i == parts - 1) length else start + size
                scope.async { downloadRange(task, start, end, i, dest, downloaded, length) }
            }
            jobs.awaitAll()
            mergeParts(task, parts, dest)
        }
        val total = if (length > 0) length else dest.length()
        task.sha256?.let { expected ->
            val actual = sha256Hex(dest)
            if (!actual.equals(expected.trim(), ignoreCase = true)) {
                updateTask(task.copy(status = DlStatus.ERREUR, error = "SHA-256 different : fichier corrompu"))
                saveTasks()
                return
            }
        }
        updateTask(task.copy(status = DlStatus.TERMINE, progress = 1f, downloadedBytes = total, totalBytes = total))
        saveTasks()
    }

    /** Telecharge une plage [start, end) dans le fichier temporaire de la partie. */
    private fun downloadRange(
        task: DlTask, start: Long, end: Long, partIndex: Int,
        dest: File, downloaded: AtomicLong, total: Long,
    ) {
        val partFile = partFile(task, partIndex)
        val already = if (partFile.exists()) partFile.length() else 0L
        val partSize = (if (end > 0) end else total) - start
        if (partSize > 0 && already >= partSize) {
            downloaded.addAndGet(already)
            return
        }
        val conn = (URL(task.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", settings.userAgent())
            if (end > 0) setRequestProperty("Range", "bytes=${start + already}-${end - 1}")
        }
        conn.inputStream.use { input ->
            RandomAccessFile(partFile, "rw").use { raf ->
                raf.seek(already)
                val buf = ByteArray(64 * 1024)
                var n: Int
                var local = already
                while (input.read(buf).also { n = it } != -1) {
                    throttle(n)
                    raf.write(buf, 0, n)
                    local += n
                    val done = downloaded.addAndGet(n.toLong())
                    if (total > 0) {
                        updateTask((find(task.id) ?: task).copy(progress = done.toFloat() / total, downloadedBytes = done))
                    }
                }
            }
        }
        conn.disconnect()
    }

    private fun mergeParts(task: DlTask, parts: Int, dest: File) {
        dest.outputStream().use { out ->
            for (i in 0 until parts) {
                partFile(task, i).inputStream().use { it.copyTo(out) }
            }
        }
        partFiles(task).forEach { it.delete() }
    }

    private fun partFiles(task: DlTask): List<File> {
        val dir = destinationDir()
        return dir.listFiles { f -> f.name.startsWith(task.id + ".part") }?.toList() ?: emptyList()
    }

    private fun partFile(task: DlTask, index: Int) =
        File(destinationDir(), "${task.id}.part$index")

    private fun countPartBytes(task: DlTask, parts: Int, length: Long): Long {
        if (parts == 1) return 0L
        var sum = 0L
        val size = if (length > 0) length / parts else 0L
        for (i in 0 until parts) {
            val f = partFile(task, i)
            if (f.exists()) {
                val want = if (i == parts - 1) length - i * size else size
                if (f.length() >= want) sum += f.length()
            }
        }
        return sum
    }

    /** HLS : recupere la playlist, telecharge les segments puis les assemble en .ts. */
    private suspend fun downloadHls(task: DlTask) {
        val playlistText = fetchText(task.url)
        val lines = playlistText.lines().map { it.trim() }
        val variant = lines.firstOrNull { it.startsWith("http") || it.endsWith(".m3u8") }
        val playlistUrl = if (lines.any { it.startsWith("#EXT-X-STREAM-INF") } && variant != null) {
            resolveUrl(task.url, variant)
        } else task.url
        val mediaText = if (playlistUrl != task.url) fetchText(playlistUrl) else playlistText
        val base = playlistUrl.substringBeforeLast("/") + "/"
        val segments = mutableListOf<String>()
        for (line in mediaText.lines().map { it.trim() }) {
            if (line.isNotEmpty() && !line.startsWith("#")) {
                segments.add(if (line.startsWith("http")) line else base + line)
            }
        }
        if (segments.isEmpty()) throw IllegalStateException("Playlist HLS vide ou illisible")
        updateTask(task.copy(status = DlStatus.EN_COURS, totalBytes = segments.size.toLong()))
        val dest = File(destinationDir(), task.fileName)
        dest.outputStream().use { out ->
            segments.forEachIndexed { index, segUrl ->
                val conn = (URL(segUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 30_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", settings.userAgent())
                }
                conn.inputStream.use { it.copyTo(out) }
                conn.disconnect()
                val done = index + 1
                updateTask(task.copy(progress = done.toFloat() / segments.size, downloadedBytes = dest.length(), totalBytes = segments.size.toLong()))
            }
        }
        updateTask(task.copy(status = DlStatus.TERMINE, progress = 1f, downloadedBytes = dest.length()))
        saveTasks()
    }

    private fun fetchText(url: String): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 30_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", settings.userAgent())
        }
        return conn.inputStream.bufferedReader().use { it.readText() }.also { conn.disconnect() }
    }

    private fun resolveUrl(base: String, ref: String): String =
        if (ref.startsWith("http")) ref else base.substringBeforeLast("/") + "/" + ref.removePrefix("/")

    private fun probe(url: String): Pair<Long, Boolean> {
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", settings.userAgent())
            }
            val length = conn.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
            val ranges = conn.getHeaderField("Accept-Ranges")?.contains("bytes") == true
            conn.disconnect()
            length to ranges
        } catch (e: Exception) {
            -1L to false
        }
    }

    /** Limite de vitesse simple : fenetre d'1 seconde, pause quand le quota est depasse. */
    private fun throttle(bytes: Int) {
        val limitBytesPerSec = settings.speedLimitKBps * 1024L
        if (limitBytesPerSec <= 0) return
        synchronized(throttleLock) {
            val now = System.currentTimeMillis()
            if (now - windowStartMs >= 1000) {
                windowStartMs = now
                windowBytes = 0
            }
            windowBytes += bytes
            if (windowBytes > limitBytesPerSec) {
                val wait = 1000 - (now - windowStartMs)
                if (wait > 0) Thread.sleep(wait)
                windowStartMs = System.currentTimeMillis()
                windowBytes = 0
            }
        }
    }

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(64 * 1024)
            var n: Int
            while (input.read(buf).also { n = it } != -1) digest.update(buf, 0, n)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun guessFileName(url: String): String {
        val raw = url.substringBefore("?").substringAfterLast("/").takeIf { it.isNotBlank() }
            ?: "video-${System.currentTimeMillis()}"
        val clean = raw.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return if (url.endsWith(".m3u8", ignoreCase = true) && !clean.endsWith(".ts")) "$clean.ts" else clean
    }

    private fun find(id: String) = _tasks.value.firstOrNull { it.id == id }

    private fun updateTask(task: DlTask) {
        _tasks.value = _tasks.value.map { if (it.id == task.id) task else it }
            .ifEmpty { listOf(task) }
            .let { list -> if (list.any { it.id == task.id }) list else list + task }
    }

    private fun saveTasks() {
        val arr = JSONArray()
        _tasks.value.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id); put("url", t.url); put("fileName", t.fileName)
                put("status", t.status.name); put("progress", t.progress.toDouble())
                put("downloadedBytes", t.downloadedBytes); put("totalBytes", t.totalBytes)
                put("error", t.error ?: ""); put("sha256", t.sha256 ?: "")
            })
        }
        tasksPrefs.edit().putString("tasks", arr.toString()).apply()
    }

    private fun loadTasks(): List<DlTask> {
        return try {
            val raw = tasksPrefs.getString("tasks", null) ?: return emptyList()
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                DlTask(
                    id = o.getString("id"), url = o.getString("url"),
                    fileName = o.getString("fileName"),
                    status = when (o.optString("status")) {
                        "TERMINE" -> DlStatus.TERMINE
                        "ERREUR" -> DlStatus.ERREUR
                        "ANNULE" -> DlStatus.ANNULE
                        else -> DlStatus.EN_PAUSE // une tache en cours au redemarrage repart en pause
                    },
                    progress = o.optDouble("progress", 0.0).toFloat(),
                    downloadedBytes = o.optLong("downloadedBytes", 0),
                    totalBytes = o.optLong("totalBytes", 0),
                    error = o.optString("error").takeIf { it.isNotBlank() },
                    sha256 = o.optString("sha256").takeIf { it.isNotBlank() },
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
