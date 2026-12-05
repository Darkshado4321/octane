// Contrat de donnees Octane — seul point commun entre les 8 modules.
// Kotlin pur, zero dependance. Versionne : ne jamais renommer un champ,
// ajouter seulement des champs avec valeur par defaut.
package com.octane.contract

const val CONTRACT_VERSION = 1

/** Conditions d'execution : elles voyagent DANS la tache, jamais via un autre module. */
data class Conditions(
    val wifiOnly: Boolean = true,
    val unmeteredOnly: Boolean = false,
    val chargingOnly: Boolean = false,
    val minBatteryPercent: Int = 0,
    val scheduledStartMinutes: Int? = null, // minutes depuis minuit, null = immediat
    val scheduledStopMinutes: Int? = null,
)

enum class EtatTache { PLANIFIE, EN_COURS, TERMINE, EN_PAUSE, ABANDONNE }

data class Tache(
    val id: String,
    val source: String,          // URL, magnet, chemin local
    val cible: String,           // chemin de destination
    val conditions: Conditions = Conditions(),
    val etat: EtatTache = EtatTache.PLANIFIE,
    val progression: Float = 0f, // 0..1
    val vitesseOctetsParSec: Long = 0,
    val erreur: String? = null,
)

enum class TypePiste { AUDIO, SOUS_TITRE, VIDEO }

data class Piste(
    val type: TypePiste,
    val langue: String,          // code ISO, ex. "fr", "ja", "en"
    val origine: String,         // "integree", "externe", "en-ligne"
    val format: String,          // "srt", "ass", "aac", "h264"...
    val emplacement: String,     // chemin ou URL
)

data class Media(
    val id: String,
    val titre: String,
    val identifiantsExternes: Map<String, String> = emptyMap(), // anilist, mal, tmdb...
    val type: String = "video",  // video / audio
    val dureeMs: Long = 0,
    val pistes: List<Piste> = emptyList(),
)

enum class StatutLecture { PLANIFIE, EN_COURS, TERMINE, EN_PAUSE, ABANDONNE, REVISIONNAGE }

/** Statut de suivi d'un media : score sur 100, comme dans la spec. */
data class Statut(
    val mediaId: String,
    val statut: StatutLecture = StatutLecture.PLANIFIE,
    val scoreSur100: Int = 0,    // 0 = non note
    val progressionMs: Long = 0,
    val vuPourcent: Int = 0,
)
