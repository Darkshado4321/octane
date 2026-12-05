# Shaders Octane — rendu vidéo

Le rendu ne passe PAS par libmpv. Pipeline v1 :

```
MediaCodec (materiel, zero-copie)
  -> Surface Vulkan / OpenGL ES
  -> [ArtCNN C4F16] si upscale >= 1.3x et 480p/720p
  -> [SSimDownscaler] si la sortie est plus petite que l'upscale
  -> [adaptive-sharpen, curve_height 1.0] toujours en dernier
  -> HDR tone-mapping (BT.2390) si contenu HDR
  -> ecran
```

Fichiers a ajouter ici (v1, a porter depuis les sources libres — Anime4K MIT,
ArtCNN MIT, SSimSuperRes LGPL, adaptive-sharpen BSD) :
- `artcnn_c4f16.glsl` — ArtCNN C4F16, le plus leger temps reel sur Dimensity 700
- `artcnn_c4f32.glsl` — reserve aux telephones plus puissants / 1080p
- `ssim_downscaler.glsl`
- `adaptive_sharpen.glsl`
- `hdr_bt2390.glsl`

Regles thermiques (module render, pas ici) :
- marge thermique < 40 % : C4F32 -> C4F16 -> off, en deux paliers.
- 1080p et plus : sharpen seul, pas d'ArtCNN (inutile, trop couteux).
- 8K : bypass total.
