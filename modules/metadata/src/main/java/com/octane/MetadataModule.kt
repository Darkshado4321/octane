package com.octane

import com.octane.contract.Media

/**
 * Module Donnees externes — Octane.
 * AniList GraphQL, MAL, Kitsu, Simkl, TMDB, identifiants croises, limites API (30 req/min AniList), cache 24 h.
 * Independant : ses reglages, son stockage (octane_metadata.db), son reseau,
 * ses journaux. Il ne communique que par le contrat de donnees.
 */
object MetadataModule {
    const val MODULE_ID = "metadata"
    fun start() { /* demarrage paresseux du module */ }
    fun settingsKeys(): List<String> = listOf("metadata_enabled")
    fun handle(media: Media) { /* recoit un Media du contrat, ne connait pas l'expediteur */ }
}
