package com.octane.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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

/** Ecran du module Rendu video. */
@Composable
fun RenderScreen(settings: RenderSettings) {
    var brightness by remember { mutableStateOf(settings.brightnessPercent) }
    var contrast by remember { mutableStateOf(settings.contrast) }
    var saturation by remember { mutableStateOf(settings.saturation) }
    var upscaler by remember { mutableStateOf(settings.upscaler) }
    var sharpen by remember { mutableStateOf(settings.sharpen) }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Reglages — Rendu video", fontSize = 20.sp)
        Text(
            "Moteur actuel (V1) : MediaPlayer, decodage materiel. " +
                "La luminosite s'applique pendant la lecture. " +
                "L'upscaling et l'accentuation passent par les shaders Vulkan (moteur V2) : " +
                "vos choix ci-dessous sont memorises et seront appliques des que le moteur V2 est actif.",
            fontSize = 14.sp,
        )
        Text("Luminosite pendant la lecture : $brightness %")
        Slider(
            value = brightness.toFloat(),
            onValueChange = { brightness = it.toInt(); settings.brightnessPercent = brightness },
            valueRange = 20f..100f,
        )
        Text("Contraste : $contrast (applique en V2)")
        Slider(
            value = contrast.toFloat(),
            onValueChange = { contrast = it.toInt(); settings.contrast = contrast },
            valueRange = -100f..100f,
        )
        Text("Saturation : $saturation (appliquee en V2)")
        Slider(
            value = saturation.toFloat(),
            onValueChange = { saturation = it.toInt(); settings.saturation = saturation },
            valueRange = -100f..100f,
        )
        Text("Amelioration d'image (upscaling)", fontSize = 18.sp)
        for (mode in UpscalerMode.entries) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                RadioButton(
                    selected = upscaler == mode,
                    onClick = { upscaler = mode; settings.upscaler = mode },
                )
                Text(
                    when (mode) {
                        UpscalerMode.DESACTIVE -> "Desactive (recommande en V1)"
                        UpscalerMode.ARTCNN_C4F16 -> "ArtCNN C4F16 — leger, pour 480p/720p"
                        UpscalerMode.ARTCNN_C4F32 -> "ArtCNN C4F32 — lourd, telephones puissants"
                    },
                )
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Accentuation (adaptive-sharpen)")
            Switch(checked = sharpen, onCheckedChange = { sharpen = it; settings.sharpen = it })
        }
        Text(
            "Chaine de shaders preparee : " +
                RenderPipeline.shaderChain(upscaler, sharpen).joinToString(" → "),
            fontSize = 13.sp,
        )
        Text(
            "Securite thermique : si le telephone chauffe, l'amelioration est " +
                "retrogradee automatiquement (C4F32 → C4F16 → desactive).",
            fontSize = 13.sp,
        )
    }
}
