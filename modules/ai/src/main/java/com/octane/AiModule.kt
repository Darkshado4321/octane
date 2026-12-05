package com.octane

import com.octane.contract.Media

/**
 * Module Assistant IA — Octane.
 * Diagnostic (lit les journaux du module), recommandations, fournisseurs OpenAI/Anthropic/Groq/OpenRouter. Cles locales, jamais synchronisees.
 * Independant : ses reglages, son stockage (octane_ai.db), son reseau,
 * ses journaux. Il ne communique que par le contrat de donnees.
 */
object AiModule {
    const val MODULE_ID = "ai"
    fun start() { /* demarrage paresseux du module */ }
    fun settingsKeys(): List<String> = listOf("ai_enabled")
    fun handle(media: Media) { /* recoit un Media du contrat, ne connait pas l'expediteur */ }
}
