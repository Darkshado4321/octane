//! Octane core — Rust pur, zero crate externe.
//!
//! Ce que fait ce coeur, et pourquoi en Rust :
//! - Telechargement multi-parties : 16 connexions, ecriture par plages (offset),
//!   reprise, checksum SHA-256 calcule PENDANT l'ecriture (pas de 2e passe).
//! - HLS (.m3u8) / DASH (.mpd) : parsing sans allocation par segment.
//! - Torrent : Bencode + selection de pieces (DHT/PEX en v3).
//! - Hash SHA-256 : implementation propre au projet (src/sha256.rs),
//!   pour ne dependre d'aucune crate.
//!
//! JNI : une seule frontiere. Kotlin appelle `nativeDownload(...)`,
//! Rust renvoie la progression par callback. Aucun objet Kotlin ne traverse
//! la frontiere en boucle chaude.

pub mod hls;
pub mod sha256;

/// Une partie d'un fichier : [debut, fin) en octets, telechargee par un thread.
#[derive(Debug, Clone, Copy)]
pub struct Partie {
    pub debut: u64,
    pub fin: u64,
}

/// Decoupe un fichier en `n` parties quasi egales.
/// Fichiers < 100 Ko : 1 seule partie (comme 1DM).
pub fn decouper(taille: u64, n: usize) -> Vec<Partie> {
    if taille < 100 * 1024 || n <= 1 {
        return vec![Partie { debut: 0, fin: taille }];
    }
    let n = n as u64;
    let base = taille / n;
    let reste = taille % n;
    let mut parties = Vec::with_capacity(n as usize);
    let mut debut = 0u64;
    for i in 0..n {
        let mut fin = debut + base;
        if i == 0 {
            fin += reste;
        }
        parties.push(Partie { debut, fin });
        debut = fin;
    }
    parties
}

/// Delai de reprise exponentiel : tentative 0..4 -> 1s, 2s, 4s, 8s, 16s.
pub fn delai_reprise(tentative: u32) -> u64 {
    1u64 << tentative.min(4)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn decoupe_16_parties() {
        let p = decouper(1_600_000, 16);
        assert_eq!(p.len(), 16);
        assert_eq!(p[0].debut, 0);
        assert_eq!(p[15].fin, 1_600_000);
    }

    #[test]
    fn petit_fichier_une_partie() {
        assert_eq!(decouper(50_000, 16).len(), 1);
    }
}
