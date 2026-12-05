package com.octane.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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

/** Ecran de reglages du module Lecteur. */
@Composable
fun PlayerSettingsScreen(settings: PlayerSettings) {
    var watchedAt by remember { mutableStateOf(settings.watchedAtPercent.toFloat()) }
    var speed by remember { mutableStateOf(settings.defaultSpeed) }
    var doubleTap by remember { mutableStateOf(settings.doubleTapSeconds.toFloat()) }
    var autoplay by remember { mutableStateOf(settings.autoplayNext) }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Reglages — Lecteur", fontSize = 20.sp)
        Text("Marquer comme vu a : ${watchedAt.toInt()} % de la video")
        Slider(
            value = watchedAt,
            onValueChange = { watchedAt = it; settings.watchedAtPercent = it.toInt() },
            valueRange = 50f..100f,
        )
        Text("Vitesse de lecture par defaut : ${speed}x")
        Slider(
            value = speed,
            onValueChange = { speed = it; settings.defaultSpeed = it },
            valueRange = 0.25f..4f,
        )
        Text("Double-tap : ${doubleTap.toInt()} secondes")
        Slider(
            value = doubleTap,
            onValueChange = { doubleTap = it; settings.doubleTapSeconds = it.toInt() },
            valueRange = 5f..30f,
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Lecture automatique de la video suivante")
            Switch(checked = autoplay, onCheckedChange = { autoplay = it; settings.autoplayNext = it })
        }
        Text(
            "Gestes en lecture : double-tap gauche/droite = -/+ ${doubleTap.toInt()} s, " +
                "glisser vertical a gauche = luminosite, a droite = volume. " +
                "Un tap affiche ou masque les controles.",
            fontSize = 13.sp,
        )
    }
}
