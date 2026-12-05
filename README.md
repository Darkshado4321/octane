# Octane — lecteur + téléchargeur modulaire, sans dépendances

**Nom :** Octane — 8 modules, 8 cylindres. Une seule app, 8 blocs indépendants.
**Cible :** Android 8+ (minSdk 26), arm64-v8a en priorité — optimisé pour le realme C33 5G
(Dimensity 700, 8 Go RAM, écran 720p) de James.
**Source de vérité :** les 9 fichiers de spécification `00` à `08` (contrat, téléchargement,
lecteur/audio, rendu vidéo, sous-titres, données externes, bibliothèque/sources, application, IA).

> Octane est une app **originale**. Elle reprend les *fonctions* que James aime
> (téléchargement multi-parties Wi-Fi seul, lecteur avec gestes, upscaling Anime4K/ArtCNN,
> sous-titres en ligne, suivi AniList/MAL, bibliothèque) sans cloner aucune app existante
> et sans embarquer leurs moteurs.

## Le choix des langages — résumé

| Couche | Langage | Pourquoi c'est le plus performant ici |
|---|---|---|
| Coque + UI + 8 modules | **Kotlin** (Jetpack Compose) | Natif Android, pas de runtime tiers (pas de Flutter/Dart, pas de React Native). Compile en bytecode optimisé, coroutines sans thread inutile. |
| Tout ce qui est chaud | **Rust** (NDK, `.so` natif) | Téléchargement multi-parties, HLS/DASH, torrent, parsing sous-titres, hash, index de recherche. Zéro GC, zéro pause, mémoire prévisible, threads OS directs. |
| Rendu vidéo | **C++ + Vulkan / OpenGL ES + GLSL** | Décodage matériel MediaCodec (plateforme), upscaling en compute shaders (Anime4K / ArtCNN). Pas de libmpv, pas de FFmpeg, pas d'ExoPlayer. |
| Données locales | **SQLite de la plateforme** | `android.database.sqlite`, un fichier par module. Pas de Room, pas de base tierce. |
| Shaders | **GLSL ES 3.1** | Les mêmes formules qu'Anime4K/ArtCNN, portées en compute, pas de moteur de rendu tiers. |

## Ce qu'on NE met PAS (et pourquoi on est plus rapides sans)

| Supprimé | Remplacé par | Gain |
|---|---|---|
| libmpv / mpv-android | MediaCodec + Surface + notre pipeline Vulkan | Démarrage plus rapide, pas de couche d'abstraction, contrôle total du thermique |
| ExoPlayer / Media3 | MediaExtractor + MediaCodec + AudioTrack (plateforme) | Moins de couches, moins de RAM, pas de mise à jour forcée |
| OkHttp / Retrofit | Client réseau Rust par module (sockets + TLS plateforme) | Un client par module = règle d'indépendance respectée, pas de pool partagé qui se bloque |
| FFmpeg | MediaCodec (matériel) + décodeurs logiciels Rust/C++ seulement si besoin | Binaire beaucoup plus petit, décodage matériel du Dimensity 700 utilisé à fond |
| libtorrent | Client BitTorrent Rust pur (Bencode, DHT, PEX — `core-native`) | Pas de `.so` de 10 Mo, contrôle des connexions, Wi-Fi seul natif |
| Coil / Glide | Décodeur d'images plateforme + cache Rust | Pas de bibliothèque d'images entière pour afficher des pochettes |
| Room / DataStore proto | SQLite plateforme + fichiers JSON par module | Démarrage instantané, chaque module lit seulement ses données |

**Dépendances totales de l'app : AndroidX (Compose, Activity, Core) + Kotlin stdlib. Rien d'autre.**
C'est le minimum possible pour une app Android moderne — tout le reste est du code à nous,
ou une API de la plateforme.

## Règle d'indépendance (venant du fichier `00`)

1. Aucun module n'importe, n'appelle ni ne lit les réglages d'un autre module.
2. Chaque module a ses réglages, son stockage, son écran de paramètres et ses journaux.
3. Chaque module qui fait du réseau possède son propre bloc réseau : proxy, DNS,
   User-Agent, délai, certificats. Pas de réseau partagé.
4. Les conditions d'exécution (Wi-Fi seul, batterie, planification) voyagent dans la
   tâche sous forme de données, jamais via un autre module.
5. La coque ne fait que lancer les modules et afficher leurs écrans de réglages.

**Seul point commun : le contrat de données** (`contract/`) — 4 objets versionnés,
sans aucune dépendance : `Tache`, `Media`, `Piste`, `Statut`.

## Les 8 modules

| # | Module | Langage principal | Cœur |
|---|---|---|---|
| 1 | `modules/download` | Rust + Kotlin | HTTP/HLS/DASH multi-parties (jusqu'à 16 connexions), torrents Rust, Wi-Fi seul, reprise, checksum |
| 2 | `modules/player` | Kotlin + C++ | Lecture, gestes, PiP, vitesse, audio (EQ 7 bandes, AutoEq), Cast |
| 3 | `modules/render` | C++/Vulkan + GLSL | MediaCodec HW, Anime4K, ArtCNN C4F16/F32, HDR tone-mapping, interpolation, ambiance |
| 4 | `modules/subtitles` | Rust + Kotlin | SRT/ASS/VTT, recherche Wyzie/SubDL/OpenSubtitles, traduction, double sous-titre |
| 5 | `modules/metadata` | Rust + Kotlin | AniList (GraphQL), MAL, Kitsu, Simkl, TMDB, identifiants croisés, limites d'API |
| 6 | `modules/library` | Kotlin + Rust | Bibliothèque, dossiers SAF, sources/extensions, recherche multi-sources |
| 7 | `modules/app` | Kotlin | Thème (AMOLED noir pur), notifications, sécurité (PIN/biométrie), sauvegarde, mises à jour |
| 8 | `modules/ai` | Kotlin + Rust | Assistant de diagnostic, recommandations, fournisseurs IA (clés locales, jamais synchronisées) |

Manga et romans sont **hors périmètre** (comme dans la spec).

## Objectifs de performance (realme C33 5G, Dimensity 700, 720p)

- Démarrage à froid : **< 800 ms** jusqu'à l'accueil.
- Lecture 480p + ArtCNN C4F16 : **< 16 ms / image** (60 fps théoriques, écran 60 Hz).
- Lecture 720p sans shader : décodage matériel, **< 5 % CPU**.
- Téléchargement : 16 parties en parallèle, reprise après coupure, vérification SHA-256 en streaming.
- RAM en lecture : **< 180 Mo**. APK : **< 25 Mo** (arm64 seul).
- Aucun module ne bloque un autre : un module en panne ne fait pas planter l'app.

## Arborescence

```
octane/
  app/                  Coque : lance les modules, rien d'autre
  contract/             Les 4 objets du contrat, zéro dépendance
  modules/download/     Module 1
  modules/player/       Module 2
  modules/render/       Module 3 (+ shaders GLSL dans render-shaders/)
  modules/subtitles/    Module 4
  modules/metadata/     Module 5
  modules/library/      Module 6
  modules/app/          Module 7
  modules/ai/           Module 8
  core-native/          Rust : téléchargement, torrent, HLS/DASH, hash, parsing
  render-shaders/       Shaders GLSL : upscaling, HDR, ambiance
  docs/ARCHITECTURE.md  Le détail complet, module par module
```

## Compiler

```bash
export JAVA_HOME=$HOME/jdk
export ANDROID_HOME=$HOME/android-sdk
./gradlew :app:assembleDebug
# APK : app/build/outputs/apk/debug/app-debug.apk
```

Le cœur Rust se compile avec `cargo ndk` (à installer une fois : `cargo install cargo-ndk`) ;
sans lui, l'app compile quand même — les modules Rust sont remplacés par des
implémentations Kotlin de secours, plus lentes, le temps du premier build.
La compilation de référence est GitHub Actions (comme pour Mélune), pas le téléphone.

## Prochaines étapes

1. **V1 — coque + modules 1, 2, 3** : téléchargement HTTP/HLS + lecteur MediaCodec +
   upscaling C4F16. C'est le cœur, le reste attend.
2. **V2** : sous-titres + métadonnées + bibliothèque.
3. **V3** : torrents Rust complets + IA + interpolation.
