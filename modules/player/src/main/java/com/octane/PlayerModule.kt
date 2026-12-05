package com.octane

import com.octane.contract.Media

/**
 * Module Lecteur et audio — Octane.
 * Lecture MediaCodec, gestes, PiP, vitesse 0.25-4x, EQ 7 bandes, AutoEq, Cast. Aucun appel aux autres modules.
 * Independant : ses reglages, son stockage (octane_player.db), son reseau,
 * ses journaux. Il ne communique que par le contrat de donnees.
 */
object PlayerModule {
    const val MODULE_ID = "player"
    fun start() { /* demarrage paresseux du module */ }
    fun settingsKeys(): List<String> = listOf("player_enabled")
    fun handle(media: Media) { /* recoit un Media du contrat, ne connait pas l'expediteur */ }
}
