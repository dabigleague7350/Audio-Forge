# Vocal-synth artwork inventory

All images in this patch are derived from the user's supplied Danbooru archive. No AI-generated character art is used. The original downloaded archive is not copied into the APK; selected images are resized to WebP while preserving the whole frame.

## Home / fanfare images

| Asset | Source post | Use | Notes |
|---|---:|---|---|
| `vocaloid_miku.webp` | 12780707 | Miku guest and Miku encore | Full original Miku illustration; no crop. |
| `vocaloid_teto.webp` | 12794326 | Teto guest | Full original Miku-and-Teto comic/duo image; Teto is visible, but this is not a solo portrait. |
| `vocaloid_ensemble.webp` | 12796429 | Full-cast gallery item | The original four-character composition, displayed whole. It is never sliced into separate images. |

The supplied archive did not contain verified separate solo artwork for Neru and Gumi. The app therefore does not fabricate portraits, split the ensemble, or repeatedly reuse the group picture as a fake solo. Those two guests use designed color-and-initial identity badges on Home and in the golden-bubble fanfare; their original appearances remain visible in the full ensemble gallery image. Individual solo art can be added later when supplied.

## Gallery files

Twenty full-frame images are included in `drawable-nodpi/vocaloid_art_<postId>.webp`:

`12770434, 12773064, 12773510, 12780707, 12780738, 12783119, 12783266, 12784083, 12784160, 12785454, 12785683, 12786154, 12789561, 12792341, 12794326, 12796015, 12796429, 12796773, 12798288, 12798694`.

- `12796015` is the original “normal / sensing danger” Miku reaction meme.
- `12798288` is an original Vocal-synth comic.
- `12796429` is the original full-cast art featuring Teto, Gumi, Miku and Neru.
- `12794326` is the full Miku-and-Teto comic image.
- `12783266` is the full Miku-and-Kagamine-Rin duo illustration.

## Ratings and permission

The archive did not include a rating metadata sidecar. The UI marks an image `SOURCE G` only where its Danbooru General rating was separately checked; other images are marked `SCREENED`, not falsely certified. The S lane is empty until source metadata and age/suitability can be checked. This is a local content filter, not a claim that every item has an official rating.

Source-post IDs are retained in the app and each preview links to the relevant Danbooru post (or known artist source). That is attribution/navigation, not a redistribution license. Check each artist's terms and obtain permission where required before shipping these images publicly.
