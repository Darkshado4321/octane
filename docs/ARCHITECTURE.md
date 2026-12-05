# Architecture Octane — détail

## 1. Pourquoi Kotlin + Rust + C++/Vulkan, et pas autre chose

### Kotlin pour la coque et l'UI
- C'est le langage natif d'Android. Aucun runtime embarqué, aucune couche
  d'interprétation. Une app Flutter embarque tout le moteur Dart + Skia (~20 Mo,
  démarrage plus lent) ; React Native embarque Hermes + le bridge JS.
  Octane n'embarque rien de tout ça.
- Jetpack Compose est la seule dépendance UI, et c'est une bibliothèque Google
  maintenue avec la plateforme. Les écrans sont des fonctions pures, sans XML lourd.
- Les coroutines Kotlin remplacent les threads Java : un téléchargement = une
  coroutine, pas un thread bloqué.

### Rust pour tout ce qui est chaud
Le GC de Kotlin/Java fait des pauses. Sur un Dimensity 700, une pause GC pendant
un téléchargement multi-parties ou un parsing HLS se voit. Rust n'a pas de GC :
- **Téléchargement** : 16 connexions en parallèle, écriture `O_DIRECT` par plages,
  reprise par offset, checksum SHA-256 calculé pendant l'écriture (pas de 2e passe).
- **HLS/DASH** : parsing des playlists `.m3u8`/`.mpd` sans allocation par segment.
- **Torrent** : Bencode, DHT, PEX, sélection de pièces — en Rust pur, sans libtorrent.
- **Sous-titres / recherche** : parsing SRT/ASS/VTT et index de recherche en Rust,
  résultats renvoyés à Kotlin par JNI en une seule copie.
- Rust ne dépend de rien : `core-native` n'a **aucune crate externe** en v1
  (le SHA-256, le Bencode et le parser HLS sont écrits dans le projet).
  Le TLS vient de la plateforme Android (Conscrypt) via JNI : pas de rustls, pas
  d'OpenSSL embarqué.

### C++ / Vulkan pour le rendu
- Décodage : **MediaCodec matériel** (`mediacodec`, zéro-copie vers la Surface).
  C'est le décodeur du téléphone, pas un décodeur logiciel.
- Upscaling : compute shaders Vulkan (ou GLSL ES 3.1 en repli OpenGL).
  Anime4K et ArtCNN sont des formules de convolution : elles se portent en compute
  sans libmpv. Chaîne v1 : `Clamp_Highlights → ArtCNN C4F16 → SSimDownscaler →
  adaptive-sharpen`. Sur écran 720p, C4F16 suffit ; C4F32 est réservé au 1080p
  branché ou aux téléphones plus puissants, avec rétrogradation thermique automatique.
- HDR : tone-mapping en shader (BT.2390 / Astra simplifié), gamut-mapping Bottosson
  simplifié. Pas de libplacebo embarqué : les 3 opérateurs utiles sont réécrits
  en ~300 lignes de GLSL.
- Interpolation : `tscale` + `video-sync display-resample` côté pipeline, avec
  plafond au taux de l'écran (60 Hz sur le C33).

## 2. Le contrat de données (seul point commun)

`contract/` — Kotlin pur, zéro dépendance, versionné (`contractVersion = 1`) :

```kotlin
Tache(id, source, cible, conditions, etat, progression)
Media(id, titre, identifiantsExternes, type, duree, pistes)
Piste(type, langue, origine, format, emplacement)   // audio / sous-titre / vidéo
Statut  // planifie / en cours / termine / pause / abandonne / revisionnage ; score /100
```

Un module qui produit un de ces objets le dépose ; un module qui en a besoin le
reçoit. Ils ne se connaissent pas. Aucun import entre modules n'est autorisé —
c'est vérifié par la règle Gradle : chaque module ne dépend que de `:contract`.

## 3. Un module = un monde

Chaque module contient, dans son propre dossier :
- `Module.kt` — point d'entrée, `start()`, `settingsScreen()`.
- `settings/` — ses réglages (clés préfixées par le module, ex. `dl_wifi_only`).
- `store/` — son stockage : un fichier SQLite à lui (`octane_<module>.db`),
  jamais la base d'un autre module.
- `net/` — son bloc réseau : son proxy, son DNS, son User-Agent, son délai,
  sa vérification de certificats. Deux modules peuvent avoir deux User-Agent
  différents, c'est voulu.
- `logs/` — ses journaux, effaçables séparément.

Les conditions d'exécution (Wi-Fi seul, batterie, planification) sont des champs
de `Tache.conditions`, pas des appels à un autre module.

## 4. Réseau par module — exemple concret

Module Téléchargement : User-Agent `Octane-DL/1.0`, DNS plateforme, proxy SOCKS5
optionnel, timeout 30 s, reprise exponentielle (5 tentatives).
Module Métadonnées : User-Agent `Octane-Meta/1.0`, limite AniList 30 req/min
appliquée dans le module, cache SQLite 24 h.
Si le module Métadonnées tombe, le téléchargement continue : il n'a jamais
appelé le module Métadonnées.

## 5. Stockage

- Bibliothèque / progression : SQLite par module.
- Fichiers téléchargés : SAF, dossier choisi par l'utilisateur, sous-dossiers par type.
- Clés API (AniList, TMDB, Wyzie…) : stockées chiffrées (AES-GCM, clé dans le
  Keystore Android), jamais exportées dans les sauvegardes, jamais synchronisées.
- Sauvegarde : un fichier ZIP par module, exportable séparément.

## 6. Ce qui est volontairement absent

- Pas de serveur, pas de compte Octane, pas de télémétrie. Aucune donnée ne
  quitte le téléphone sauf vers les services que l'utilisateur a configurés
  (AniList, TMDB…), avec sa clé à lui.
- Pas de pub, pas de suivi.
- Pas de WebView pour le navigateur intégré v1 : détection vidéo par analyse
  des réponses réseau du module Téléchargement, pas par injection JS.

## 7. Plan de livraison

- **V1** : coque + contrat + download (HTTP/HLS) + player (MediaCodec) +
  render (C4F16). Test sur le C33 : 480p anime, stats visibles.
- **V2** : subtitles + metadata + library.
- **V3** : torrent Rust + app (thème/sauvegarde) + ai.
