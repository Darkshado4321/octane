package com.octane.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Coque Octane : elle ne fait QUE lancer les modules et afficher leurs ecrans.
 * Aucune logique metier ici. Aucun reseau ici. Aucun reglage partage ici.
 * Chaque module est demarre paresseusement, a la demande.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Column(Modifier.padding(16.dp)) {
                    Text("Octane 0.1.0 — coque", style = MaterialTheme.typography.titleLarge)
                    Text("8 modules independants. Aucun module ne connait les autres.")
                    Text("V1 : Telechargement + Lecteur + Rendu.")
                    Text("Voir docs/ARCHITECTURE.md pour la suite.")
                }
            }
        }
    }
}
