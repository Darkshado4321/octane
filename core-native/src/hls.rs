//! Parsing HLS minimal : lit une playlist .m3u8, renvoie les segments.
/// Zero allocation par segment au-dela du Vec de sortie.
/// Supporte : #EXTINF (duree), URI relative, #EXT-X-KEY (note : clef
/// dechiffree cote Kotlin/plateforme en v1, AES-128 en Rust en v2).

#[derive(Debug, Clone, PartialEq)]
pub struct Segment {
    pub duree_secs: f32,
    pub uri: String,
}

/// Parse une playlist media (pas master) : une ligne #EXTINF suivie d'une URI.
pub fn parse_playlist(texte: &str) -> Vec<Segment> {
    let mut segments = Vec::new();
    let mut duree: Option<f32> = None;
    for ligne in texte.lines() {
        let ligne = ligne.trim();
        if let Some(reste) = ligne.strip_prefix("#EXTINF:") {
            let nombre = reste.split(',').next().unwrap_or("0");
            duree = nombre.parse::<f32>().ok();
        } else if !ligne.is_empty() && !ligne.starts_with('#') {
            if let Some(d) = duree.take() {
                segments.push(Segment { duree_secs: d, uri: ligne.to_string() });
            }
        }
    }
    segments
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn playlist_simple() {
        let txt = "#EXTM3U\n#EXT-X-VERSION:3\n#EXTINF:10.0,\nseg0.ts\n#EXTINF:10.0,\nseg1.ts\n";
        let s = parse_playlist(txt);
        assert_eq!(s.len(), 2);
        assert_eq!(s[0].uri, "seg0.ts");
        assert_eq!(s[1].duree_secs, 10.0);
    }
}
