# Module Telechargement

HTTP/HLS/DASH multi-parties (16 connexions), torrents Rust, Wi-Fi seul, reprise, checksum SHA-256. Son propre bloc reseau : proxy, DNS, User-Agent Octane-DL/1.0.

Regles : voir `docs/ARCHITECTURE.md` et `00-contrat-et-regles.md`.
- Reglages : prefixe `download_`
- Stockage : `octane_download.db`
- Reseau : bloc propre au module (proxy, DNS, User-Agent, delai, certificats).
