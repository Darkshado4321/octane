package com.octane

import com.octane.contract.Media

/**
 * Module Rendu video — Octane.
 * MediaCodec materiel, ArtCNN C4F16/F32, Anime4K, HDR BT.2390, interpolation, ambiance. Shaders dans render-shaders/. Retrogradation thermique auto.
 * Independant : ses reglages, son stockage (octane_render.db), son reseau,
 * ses journaux. Il ne communique que par le contrat de donnees.
 */
object RenderModule {
    const val MODULE_ID = "render"
    fun start() { /* demarrage paresseux du module */ }
    fun settingsKeys(): List<String> = listOf("render_enabled")
    fun handle(media: Media) { /* recoit un Media du contrat, ne connait pas l'expediteur */ }
}
