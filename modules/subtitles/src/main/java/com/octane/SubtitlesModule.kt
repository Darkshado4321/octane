package com.octane

import com.octane.contract.Media

/**
 * Module Sous-titres et commentaires — Octane.
 * SRT/ASS/VTT, recherche Wyzie/SubDL/OpenSubtitles, traduction, double sous-titre, commentaires en surimpression.
 * Independant : ses reglages, son stockage (octane_subtitles.db), son reseau,
 * ses journaux. Il ne communique que par le contrat de donnees.
 */
object SubtitlesModule {
    const val MODULE_ID = "subtitles"
    fun start() { /* demarrage paresseux du module */ }
    fun settingsKeys(): List<String> = listOf("subtitles_enabled")
    fun handle(media: Media) { /* recoit un Media du contrat, ne connait pas l'expediteur */ }
}
