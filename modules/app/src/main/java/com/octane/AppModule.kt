package com.octane

import com.octane.contract.Media

/**
 * Module Application — Octane.
 * Theme AMOLED noir pur, notifications, securite PIN/biometrie, sauvegarde ZIP par module, mises a jour GitHub.
 * Independant : ses reglages, son stockage (octane_app.db), son reseau,
 * ses journaux. Il ne communique que par le contrat de donnees.
 */
object AppModule {
    const val MODULE_ID = "app"
    fun start() { /* demarrage paresseux du module */ }
    fun settingsKeys(): List<String> = listOf("app_enabled")
    fun handle(media: Media) { /* recoit un Media du contrat, ne connait pas l'expediteur */ }
}
