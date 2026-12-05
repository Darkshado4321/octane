package com.octane.subtitles

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Ecran du module Sous-titres. */
@Composable
fun SubtitleScreen(settings: SubtitleSettings, onPickFile: () -> Unit, currentFile: String?) {
    var enabled by remember { mutableStateOf(settings.enabled) }
    var delay by remember { mutableStateOf(settings.delayMs.toFloat()) }
    var size by remember { mutableStateOf(settings.fontSizeSp.toFloat()) }
    var color by remember { mutableStateOf(settings.colorName) }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Reglages — Sous-titres", fontSize = 20.sp)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Afficher les sous-titres")
            Switch(checked = enabled, onCheckedChange = { enabled = it; settings.enabled = it })
        }
        Button(onClick = onPickFile, modifier = Modifier.fillMaxWidth()) {
            Text("Charger un fichier de sous-titres (.srt, .vtt, .ass)")
        }
        Text(
            "Fichier actuel : ${currentFile ?: "aucun"}",
            fontSize = 14.sp,
        )
        Text("Delai : ${delay.toInt()} ms (negatif = sous-titres en avance)")
        Slider(
            value = delay,
            onValueChange = { delay = it; settings.delayMs = it.toInt() },
            valueRange = -5000f..5000f,
        )
        Text("Taille du texte : ${size.toInt()} sp")
        Slider(
            value = size,
            onValueChange = { size = it; settings.fontSizeSp = it.toInt() },
            valueRange = 12f..32f,
        )
        Text("Couleur du texte", fontSize = 18.sp)
        for (c in listOf("Blanc", "Jaune", "Cyan")) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = color == c,
                    onClick = { color = c; settings.colorName = c },
                )
                Text(c)
            }
        }
        Text(
            "Formats lus : SRT, WebVTT et ASS (lignes Dialogue). " +
                "La recherche de sous-titres en ligne (Wyzie, OpenSubtitles) arrive en V2.",
            fontSize = 13.sp,
        )
    }
}
