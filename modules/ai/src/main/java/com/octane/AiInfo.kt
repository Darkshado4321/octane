package com.octane.ai

/** Reglages propres au module Assistant IA (V1 : diagnostic seulement). */
object AiInfo {
    /** V1 : pas d'IA generative, pas d'appel reseau. Le module affiche un diagnostic. */
    const val NOTE_V1 =
        "V1 : cet ecran est un diagnostic, pas un assistant IA complet. " +
            "Il affiche l'etat des 8 modules et les journaux de l'app. " +
            "Les recommandations IA et les fournisseurs (OpenAI, Anthropic, Groq...) arrivent en V2, " +
            "avec vos propres cles API, stockees localement et jamais synchronisees."

    fun diagnostics(moduleStates: List<Pair<String, String>>): String {
        val sb = StringBuilder()
        sb.appendLine("Diagnostic Octane V1")
        for ((name, state) in moduleStates) sb.appendLine("- $name : $state")
        return sb.toString()
    }
}
