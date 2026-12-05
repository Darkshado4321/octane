package com.octane.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Ecran du module Assistant IA — V1 : diagnostic seulement. */
@Composable
fun AiScreen(moduleStates: List<Pair<String, String>>, logs: List<String>) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Assistant IA — Diagnostic", fontSize = 20.sp)
        Text(AiInfo.NOTE_V1, fontSize = 14.sp)
        Text("Etat des modules", fontSize = 18.sp)
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(moduleStates) { (name, state) ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp)) {
                        Text(name, fontSize = 16.sp)
                        Text(state, fontSize = 13.sp)
                    }
                }
            }
            item {
                Text("Journaux de l'app", fontSize = 18.sp)
            }
            items(logs) { line ->
                Text(line, fontSize = 12.sp)
            }
            if (logs.isEmpty()) {
                item { Text("Aucun journal pour le moment.", fontSize = 13.sp) }
            }
        }
    }
}
