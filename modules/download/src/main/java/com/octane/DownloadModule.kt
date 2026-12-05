package com.octane

import com.octane.contract.Media

/**
 * Module Telechargement — Octane.
 * HTTP/HLS/DASH multi-parties (16 connexions), torrents Rust, Wi-Fi seul, reprise, checksum SHA-256. Son propre bloc reseau : proxy, DNS, User-Agent Octane-DL/1.0.
 * Independant : ses reglages, son stockage (octane_download.db), son reseau,
 * ses journaux. Il ne communique que par le contrat de donnees.
 */
object DownloadModule {
    const val MODULE_ID = "download"
    fun start() { /* demarrage paresseux du module */ }
    fun settingsKeys(): List<String> = listOf("download_enabled")
    fun handle(media: Media) { /* recoit un Media du contrat, ne connait pas l'expediteur */ }
}
