package com.octane

import com.octane.contract.Media

/**
 * Module Bibliotheque, sources et recherche — Octane.
 * Bibliotheque locale, dossiers SAF, sources/extensions, recherche multi-sources, historique.
 * Independant : ses reglages, son stockage (octane_library.db), son reseau,
 * ses journaux. Il ne communique que par le contrat de donnees.
 */
object LibraryModule {
    const val MODULE_ID = "library"
    fun start() { /* demarrage paresseux du module */ }
    fun settingsKeys(): List<String> = listOf("library_enabled")
    fun handle(media: Media) { /* recoit un Media du contrat, ne connait pas l'expediteur */ }
}
