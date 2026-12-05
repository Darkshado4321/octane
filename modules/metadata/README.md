# Module Donnees externes

AniList GraphQL, MAL, Kitsu, Simkl, TMDB, identifiants croises, limites API (30 req/min AniList), cache 24 h.

Regles : voir `docs/ARCHITECTURE.md` et `00-contrat-et-regles.md`.
- Reglages : prefixe `metadata_`
- Stockage : `octane_metadata.db`
- Reseau : bloc propre au module (proxy, DNS, User-Agent, delai, certificats).
