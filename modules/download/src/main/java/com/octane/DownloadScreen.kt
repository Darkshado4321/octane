package com.octane.download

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Ecran du module Telechargement : ajout d'URL + liste des taches + reglages propres. */
@Composable
fun DownloadScreen(engine: DownloadEngine) {
    val tasks by engine.tasks.collectAsState()
    val settings = engine.settings
    var url by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf("") }
    var sha by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var wifiOnly by remember { mutableStateOf(settings.wifiOnly) }
    var parts by remember { mutableStateOf(settings.maxParts.toFloat()) }
    var speedLimit by remember { mutableStateOf(settings.speedLimitKBps.toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Nouveau telechargement", fontSize = 20.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = url, onValueChange = { url = it },
                label = { Text("URL de la video ou du fichier") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            OutlinedTextField(
                value = fileName, onValueChange = { fileName = it },
                label = { Text("Nom du fichier (optionnel)") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            OutlinedTextField(
                value = sha, onValueChange = { sha = it },
                label = { Text("SHA-256 attendu (optionnel)") },
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = {
                    if (url.isBlank()) {
                        message = "Collez d'abord une URL."
                    } else if (url.endsWith(".torrent", ignoreCase = true) || url.startsWith("magnet:")) {
                        message = "Les torrents arrivent en V2. Collez une URL HTTP ou un lien .m3u8."
                    } else {
                        engine.addDownload(url, fileName.ifBlank { null }, sha.ifBlank { null })
                        message = "Telechargement ajoute."
                        url = ""
                        fileName = ""
                        sha = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Telecharger") }
            if (message.isNotBlank()) Text(message, fontSize = 14.sp)
            Text(
                "Destination : Telechargements / Octane" +
                    if (settings.subFolder.isBlank()) "" else " / ${settings.subFolder}",
                fontSize = 13.sp,
            )
        }
        items(tasks, key = { it.id }) { task ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(task.fileName, fontSize = 16.sp)
                    Text(
                        when (task.status) {
                            DlStatus.EN_FILE -> "En file d'attente"
                            DlStatus.EN_COURS -> "Telechargement… ${(task.progress * 100).toInt()} %"
                            DlStatus.EN_PAUSE -> "En pause" + (task.error?.let { " — $it" } ?: "")
                            DlStatus.TERMINE -> "Termine"
                            DlStatus.ERREUR -> "Erreur : ${task.error ?: "inconnue"}"
                            DlStatus.ANNULE -> "Annule"
                        },
                        fontSize = 13.sp,
                    )
                    if (task.status == DlStatus.EN_COURS || task.status == DlStatus.EN_PAUSE) {
                        LinearProgressIndicator(
                            progress = { task.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        when (task.status) {
                            DlStatus.EN_COURS -> OutlinedButton(onClick = { engine.pause(task.id) }) { Text("Pause") }
                            DlStatus.EN_PAUSE, DlStatus.ERREUR -> OutlinedButton(onClick = { engine.resume(task.id) }) { Text("Reprendre") }
                            else -> Unit
                        }
                        if (task.status != DlStatus.TERMINE) {
                            OutlinedButton(onClick = { engine.cancel(task.id) }) { Text("Annuler") }
                        }
                    }
                }
            }
        }
        item {
            Text("Reglages — Telechargement", fontSize = 20.sp)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Wi-Fi seul")
                Switch(
                    checked = wifiOnly,
                    onCheckedChange = { wifiOnly = it; settings.wifiOnly = it },
                )
            }
            Text("Parties en parallele : ${parts.toInt()} (1 a 16)")
            Slider(
                value = parts, onValueChange = { parts = it; settings.maxParts = it.toInt() },
                valueRange = 1f..16f, steps = 14,
            )
            OutlinedTextField(
                value = speedLimit,
                onValueChange = {
                    speedLimit = it.filter { c -> c.isDigit() }
                    settings.speedLimitKBps = speedLimit.toIntOrNull() ?: 0
                },
                label = { Text("Limite de vitesse (Ko/s, 0 = illimitee)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(), singleLine = true,
            )
            Text(
                "Astuce : la reprise fonctionne apres une coupure, les parties deja " +
                    "telechargees ne sont pas re-telechargees.",
                fontSize = 13.sp,
            )
        }
    }
}
