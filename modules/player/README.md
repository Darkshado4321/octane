# Module Lecteur et audio

Lecture MediaCodec, gestes, PiP, vitesse 0.25-4x, EQ 7 bandes, AutoEq, Cast. Aucun appel aux autres modules.

Regles : voir `docs/ARCHITECTURE.md` et `00-contrat-et-regles.md`.
- Reglages : prefixe `player_`
- Stockage : `octane_player.db`
- Reseau : bloc propre au module (proxy, DNS, User-Agent, delai, certificats).
