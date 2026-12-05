package com.octane.library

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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.octane.contract.VideoItem

/** Ecran du module Bibliotheque : recherche, dossier SAF, liste des videos. */
@Composable
fun LibraryScreen(
    store: LibraryStore,
    videos: List<VideoItem>,
    watchedIds: Set<String>,
    onPlay: (VideoItem) -> Unit,
    onChooseFolder: () -> Unit,
    onRefresh: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val shown = remember(query, videos) {
        if (query.isBlank()) videos
        else videos.filter { it.titre.lowercase().contains(query.trim().lowercase()) }
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Rechercher une video") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRefresh) { Text("Analyser") }
            OutlinedButton(onClick = onChooseFolder) { Text("Choisir un dossier") }
        }
        Text(
            if (store.settings.folderUri.isBlank()) "Dossier : tout l'appareil"
            else "Dossier choisi : oui (SAF)",
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(8.dp))
        if (shown.isEmpty()) {
            Text("Aucune video trouvee. Accordez l'acces aux videos, ou choisissez un dossier.")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(shown, key = { it.id }) { video ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onPlay(video) },
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(video.titre, fontSize = 16.sp)
                        Text(
                            buildString {
                                append(LibraryStore.formatDuration(video.dureeMs))
                                val size = LibraryStore.formatSize(video.tailleOctets)
                                if (size.isNotEmpty()) append("  •  $size")
                                if (video.id in watchedIds) append("  •  Vu")
                            },
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }
    }
}
