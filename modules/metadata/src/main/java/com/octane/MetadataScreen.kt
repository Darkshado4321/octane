package com.octane.metadata

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Ecran du module Donnees externes : cle TMDB personnelle + recherche. */
@Composable
fun MetadataScreen(settings: MetadataSettings) {
    val client = remember { MetadataClient(settings) }
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf(settings.tmdbApiKey) }
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<MetadataResult>>(emptyList()) }
    var message by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Metadonnees — recherche en ligne", fontSize = 20.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it; settings.tmdbApiKey = it },
            label = { Text("Votre cle API TMDB personnelle") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(), singleLine = true,
        )
        Text(
            "La cle n'est jamais envoyee ailleurs que vers api.themoviedb.org, " +
                "n'est jamais synchronisee et n'est pas incluse dans les sauvegardes. " +
                "Sans cle, la recherche en ligne reste desactivee : la recherche locale " +
                "par nom de fichier fonctionne dans la Bibliotheque.",
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it },
            label = { Text("Titre du film ou de la serie") },
            modifier = Modifier.fillMaxWidth(), singleLine = true,
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                if (query.isBlank()) {
                    message = "Entrez d'abord un titre."
                    return@Button
                }
                searching = true
                message = ""
                scope.launch {
                    client.searchTmdb(query).onSuccess {
                        results = it
                        message = if (it.isEmpty()) "Aucun resultat." else ""
                    }.onFailure {
                        results = emptyList()
                        message = it.message ?: "Erreur inconnue."
                    }
                    searching = false
                }
            },
            modifier = Modifier.fillMaxWidth(),
            enabled = !searching,
        ) { Text(if (searching) "Recherche…" else "Rechercher") }
        if (message.isNotBlank()) Text(message, fontSize = 14.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(results) { r ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${r.title} (${r.year}) — ${r.type}", fontSize = 16.sp)
                        if (r.overview.isNotBlank()) Text(r.overview, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
