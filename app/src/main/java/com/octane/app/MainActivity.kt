package com.octane.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.octane.ai.AiInfo
import com.octane.ai.AiScreen
import com.octane.appmodule.AppScreen
import com.octane.appmodule.AppSettings
import com.octane.appmodule.OctaneLog
import com.octane.contract.SubtitleCue
import com.octane.contract.VideoItem
import com.octane.download.DownloadEngine
import com.octane.download.DownloadScreen
import com.octane.library.LibraryScreen
import com.octane.library.LibraryStore
import com.octane.library.RecentStore
import com.octane.metadata.MetadataScreen
import com.octane.metadata.MetadataSettings
import com.octane.player.PlaybackStore
import com.octane.player.PlayerScreen
import com.octane.player.PlayerSettings
import com.octane.player.PlayerSettingsScreen
import com.octane.render.RenderScreen
import com.octane.render.RenderSettings
import com.octane.subtitles.SubtitleParser
import com.octane.subtitles.SubtitleScreen
import com.octane.subtitles.SubtitleSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private sealed interface Screen {
    data object Home : Screen
    data object Library : Screen
    data object Downloads : Screen
    data object SettingsHub : Screen
    data class ModuleSettings(val module: String) : Screen
    data class Player(val video: VideoItem) : Screen
}

private val MODULES = listOf(
    "download" to "Telechargement",
    "player" to "Lecteur et audio",
    "render" to "Rendu video",
    "subtitles" to "Sous-titres",
    "metadata" to "Donnees externes",
    "library" to "Bibliotheque et sources",
    "app" to "Application",
    "ai" to "Assistant IA",
)

/**
 * Coque Octane : elle lance les modules et affiche leurs ecrans, rien d'autre.
 * Aucune logique metier, aucun reseau, aucun reglage partage ici.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        OctaneLog.add("App", "Demarrage d'Octane 1.0.0")
        setContent { OctaneApp() }
    }
}

@Composable
private fun OctaneApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Un seul objet par module, cree une fois.
    val downloadEngine = remember { DownloadEngine(context.applicationContext) }
    val libraryStore = remember { LibraryStore(context.applicationContext) }
    val recentStore = remember { RecentStore(context.applicationContext) }
    val playbackStore = remember { PlaybackStore(context.applicationContext) }
    val playerSettings = remember { PlayerSettings(context.applicationContext) }
    val renderSettings = remember { RenderSettings(context.applicationContext) }
    val subtitleSettings = remember { SubtitleSettings(context.applicationContext) }
    val metadataSettings = remember { MetadataSettings(context.applicationContext) }
    val appSettings = remember { AppSettings(context.applicationContext) }

    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var subtitleCues by remember { mutableStateOf<List<SubtitleCue>>(emptyList()) }
    var subtitleFileName by remember { mutableStateOf<String?>(null) }
    var backupMessage by remember { mutableStateOf("") }
    var permissionWarning by remember { mutableStateOf(false) }

    fun refreshVideos() {
        scope.launch {
            val found = withContext(Dispatchers.IO) { libraryStore.scanVideos() }
            videos = found
        }
    }

    // Permissions : videos + notifications.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { granted ->
        permissionWarning = granted.values.any { !it }
        if (granted.values.all { it }) refreshVideos()
    }
    LaunchedEffect(Unit) {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) {
            perms += Manifest.permission.READ_MEDIA_VIDEO
            perms += Manifest.permission.POST_NOTIFICATIONS
        } else {
            perms += Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray())
        else refreshVideos()
    }

    // Choix du dossier de bibliotheque (SAF).
    val folderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            libraryStore.settings.folderUri = uri.toString()
            OctaneLog.add("Bibliotheque", "Dossier choisi : $uri")
            refreshVideos()
        }
    }

    // Chargement d'un fichier de sous-titres.
    val subtitleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val (name, text) = withContext(Dispatchers.IO) {
                    val displayName = uri.lastPathSegment?.substringAfterLast("/") ?: "sous-titres.srt"
                    val content = context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.use { it.readText() } ?: ""
                    displayName to content
                }
                subtitleCues = SubtitleParser.parse(text, name)
                subtitleFileName = name
                OctaneLog.add("Sous-titres", "Fichier charge : $name (${subtitleCues.size} lignes)")
            }
        }
    }

    // Sauvegarde / restauration des reglages (cles API exclues).
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val json = JSONObject().apply {
                    put("download", JSONObject(downloadEngine.settings.snapshot()))
                    put("player", JSONObject(playerSettings.snapshot()))
                    put("render", JSONObject(renderSettings.snapshot()))
                    put("subtitles", JSONObject(subtitleSettings.snapshot()))
                    put("metadata", JSONObject()) // cle API jamais exportee
                    put("library", JSONObject(libraryStore.settings.snapshot()))
                    put("app", JSONObject(appSettings.snapshot()))
                }
                runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use {
                            it.write(json.toString(2).toByteArray())
                        }
                    }
                    backupMessage = "Sauvegarde ecrite."
                }.onFailure { backupMessage = "Echec de la sauvegarde : ${it.message}" }
            }
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val text = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)
                            ?.bufferedReader()?.use { it.readText() } ?: ""
                    }
                    val json = JSONObject(text)
                    fun restoreSection(key: String, restore: (Map<String, String>) -> Unit) {
                        val obj = json.optJSONObject(key) ?: return
                        val map = mutableMapOf<String, String>()
                        obj.keys().forEach { k -> map[k] = obj.getString(k) }
                        restore(map)
                    }
                    restoreSection("download") { downloadEngine.settings.restore(it) }
                    restoreSection("player") { playerSettings.restore(it) }
                    restoreSection("render") { renderSettings.restore(it) }
                    restoreSection("subtitles") { subtitleSettings.restore(it) }
                    restoreSection("library") { libraryStore.settings.restore(it) }
                    restoreSection("app") { appSettings.restore(it) }
                    backupMessage = "Sauvegarde restauree. Rouvrez les reglages pour voir les valeurs."
                }.onFailure { backupMessage = "Echec de la restauration : ${it.message}" }
            }
        }
    }

    val amoled = appSettings.amoled
    val colors = darkColorScheme(
        primary = Color(0xFF8AB4F8),
        background = if (amoled) Color.Black else Color(0xFF121212),
        surface = if (amoled) Color.Black else Color(0xFF1E1E1E),
    )

    MaterialTheme(colorScheme = colors) {
        Scaffold(
            bottomBar = {
                if (screen !is Screen.Player) {
                    NavigationBar {
                        NavigationBarItem(
                            selected = screen == Screen.Home,
                            onClick = { screen = Screen.Home },
                            icon = {}, label = { Text("Accueil") },
                        )
                        NavigationBarItem(
                            selected = screen == Screen.Library,
                            onClick = { screen = Screen.Library; refreshVideos() },
                            icon = {}, label = { Text("Bibliotheque") },
                        )
                        NavigationBarItem(
                            selected = screen == Screen.Downloads,
                            onClick = { screen = Screen.Downloads },
                            icon = {}, label = { Text("Telecharg.") },
                        )
                        NavigationBarItem(
                            selected = screen is Screen.SettingsHub || screen is Screen.ModuleSettings,
                            onClick = { screen = Screen.SettingsHub },
                            icon = {}, label = { Text("Reglages") },
                        )
                    }
                }
            },
        ) { padding ->
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) {
                when (val s = screen) {
                    Screen.Home -> HomeScreen(
                        videos = videos,
                        recent = recentStore.get(),
                        resume = playbackStore.resumeList(),
                        permissionWarning = permissionWarning,
                        onPlay = { video ->
                            recentStore.add(video)
                            screen = Screen.Player(video)
                        },
                        onOpenLibrary = { screen = Screen.Library; refreshVideos() },
                        onOpenDownloads = { screen = Screen.Downloads },
                    )
                    Screen.Library -> LibraryScreen(
                        store = libraryStore,
                        videos = videos,
                        watchedIds = videos.filter { playbackStore.isWatched(it.id) }.map { it.id }.toSet(),
                        onPlay = { video ->
                            recentStore.add(video)
                            screen = Screen.Player(video)
                        },
                        onChooseFolder = { folderLauncher.launch(null) },
                        onRefresh = { refreshVideos() },
                    )
                    Screen.Downloads -> DownloadScreen(engine = downloadEngine)
                    Screen.SettingsHub -> SettingsHubScreen(
                        onOpenModule = { screen = Screen.ModuleSettings(it) },
                    )
                    is Screen.ModuleSettings -> when (s.module) {
                        "download" -> DownloadScreen(engine = downloadEngine)
                        "player" -> PlayerSettingsScreen(settings = playerSettings)
                        "render" -> RenderScreen(settings = renderSettings)
                        "subtitles" -> SubtitleScreen(
                            settings = subtitleSettings,
                            onPickFile = { subtitleLauncher.launch(arrayOf("*/*")) },
                            currentFile = subtitleFileName,
                        )
                        "metadata" -> MetadataScreen(settings = metadataSettings)
                        "library" -> LibraryScreen(
                            store = libraryStore,
                            videos = videos,
                            watchedIds = videos.filter { playbackStore.isWatched(it.id) }.map { it.id }.toSet(),
                            onPlay = { video ->
                                recentStore.add(video)
                                screen = Screen.Player(video)
                            },
                            onChooseFolder = { folderLauncher.launch(null) },
                            onRefresh = { refreshVideos() },
                        )
                        "app" -> AppScreen(
                            settings = appSettings,
                            onBackup = { backupLauncher.launch("octane-sauvegarde.json") },
                            onRestore = { restoreLauncher.launch(arrayOf("application/json")) },
                            backupMessage = backupMessage,
                        )
                        "ai" -> AiScreen(
                            moduleStates = listOf(
                                "Telechargement" to downloadEngine.settings.diagnostics(),
                                "Lecteur" to playerSettings.diagnostics(),
                                "Rendu" to renderSettings.diagnostics(),
                                "Sous-titres" to subtitleSettings.diagnostics(),
                                "Metadonnees" to metadataSettings.diagnostics(),
                                "Bibliotheque" to libraryStore.settings.diagnostics(),
                                "Application" to appSettings.diagnostics(),
                                "Assistant IA" to AiInfo.NOTE_V1,
                            ),
                            logs = OctaneLog.all(),
                        )
                        else -> SettingsHubScreen(onOpenModule = { screen = Screen.ModuleSettings(it) })
                    }
                    is Screen.Player -> PlayerScreen(
                        video = s.video,
                        settings = playerSettings,
                        store = playbackStore,
                        subtitleCues = subtitleCues,
                        subtitleEnabled = subtitleSettings.enabled,
                        subtitleDelayMs = subtitleSettings.delayMs,
                        subtitleFontSizeSp = subtitleSettings.fontSizeSp,
                        subtitleColorName = subtitleSettings.colorName,
                        subtitleFileName = subtitleFileName,
                        brightnessPercent = renderSettings.brightnessPercent,
                        onExit = { screen = Screen.Home },
                        onPickSubtitles = { subtitleLauncher.launch(arrayOf("*/*")) },
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    videos: List<VideoItem>,
    recent: List<VideoItem>,
    resume: List<Pair<String, PlaybackStore.Progress>>,
    permissionWarning: Boolean,
    onPlay: (VideoItem) -> Unit,
    onOpenLibrary: () -> Unit,
    onOpenDownloads: () -> Unit,
) {
    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Octane", fontSize = 28.sp)
            Text("Une seule application, 8 modules independants.", fontSize = 14.sp)
            if (permissionWarning) {
                Text(
                    "Attention : l'acces aux videos n'est pas accorde. " +
                        "Ouvrez les reglages Android > Octane > Autorisations pour l'activer.",
                    fontSize = 14.sp,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpenLibrary) { Text("Bibliotheque") }
                OutlinedButton(onClick = onOpenDownloads) { Text("Telecharger") }
            }
        }
        if (resume.isNotEmpty()) {
            item { Text("Reprendre", fontSize = 20.sp) }
            val byId = (videos + recent).associateBy { it.id }
            items(resume.take(5)) { (id, progress) ->
                val video = byId[id] ?: return@items
                Card(Modifier.fillMaxWidth().clickable { onPlay(video) }) {
                    Column(Modifier.padding(12.dp)) {
                        Text(video.titre, fontSize = 16.sp)
                        Text("Reprise a ${progress.percent} %", fontSize = 13.sp)
                    }
                }
            }
        }
        item {
            Text("Videos recentes", fontSize = 20.sp)
            if (videos.isEmpty()) {
                Text("Aucune video trouvee pour le moment. Lancez « Analyser » dans la Bibliotheque.")
            }
        }
        items(videos.take(10), key = { it.id }) { video ->
            Card(Modifier.fillMaxWidth().clickable { onPlay(video) }) {
                Row(
                    Modifier.padding(12.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(video.titre, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    Text(
                        com.octane.library.LibraryStore.formatDuration(video.dureeMs),
                        fontSize = 13.sp,
                    )
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
}

@Composable
private fun SettingsHubScreen(onOpenModule: (String) -> Unit) {
    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { Text("Reglages par module", fontSize = 20.sp) }
        item {
            Text(
                "Chaque module a ses propres reglages, son stockage et ses journaux. " +
                    "Aucun module ne lit les reglages d'un autre.",
                fontSize = 14.sp,
            )
        }
        items(MODULES) { (id, name) ->
            Card(Modifier.fillMaxWidth().clickable { onOpenModule(id) }) {
                Text(name, fontSize = 16.sp, modifier = Modifier.padding(16.dp))
            }
        }
    }
}
