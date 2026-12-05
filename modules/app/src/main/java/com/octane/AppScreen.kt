package com.octane.appmodule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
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

/** Ecran du module Application : theme, notifications, sauvegarde. */
@Composable
fun AppScreen(
    settings: AppSettings,
    onBackup: () -> Unit,
    onRestore: () -> Unit,
    backupMessage: String,
) {
    var amoled by remember { mutableStateOf(settings.amoled) }
    var notifications by remember { mutableStateOf(settings.notificationsEnabled) }

    Column(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Reglages — Application", fontSize = 20.sp)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Noir pur AMOLED")
            Switch(checked = amoled, onCheckedChange = { amoled = it; settings.amoled = it })
        }
        Text(
            "Avec le noir pur, le fond de l'app est noir #000000 : ideal pour l'ecran OLED " +
                "et pour economiser la batterie. Sans, le fond est gris tres sombre.",
            fontSize = 13.sp,
        )
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Notifications")
            Switch(
                checked = notifications,
                onCheckedChange = { notifications = it; settings.notificationsEnabled = it },
            )
        }
        Text("Sauvegarde des reglages", fontSize = 18.sp)
        Text(
            "La sauvegarde contient les reglages des 8 modules. Les cles API ne sont " +
                "jamais incluses. La restauration demande un redemarrage de l'ecran.",
            fontSize = 13.sp,
        )
        Button(onClick = onBackup, modifier = Modifier.fillMaxWidth()) {
            Text("Sauvegarder les reglages (fichier JSON)")
        }
        OutlinedButton(onClick = onRestore, modifier = Modifier.fillMaxWidth()) {
            Text("Restaurer une sauvegarde")
        }
        if (backupMessage.isNotBlank()) Text(backupMessage, fontSize = 14.sp)
        Text("Octane 1.0.0 — une seule application, 8 modules independants.", fontSize = 13.sp)
    }
}
