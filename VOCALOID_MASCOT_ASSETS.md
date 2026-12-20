# Vocal-synth guest artwork pack

This patch expands the original four-guest Home companion into a small, browsable artwork collection.

## In-app experience

- Home keeps the compact four-person companion rotation: Miku, Teto, Neru, and Gumi.
- Golden Bubble keeps the same character stickers and reaction animation.
- The rhythm-game start screen has a **Guests** tab with the four-character roster and a swipeable art gallery.
- The gallery opens in the **G** lane. The **S** lane requires an explicit confirmation and is not used on Home or in gameplay reactions.
- Tap a gallery card to inspect it at a larger size. The preview includes a link to its original Danbooru post.
- Artwork cards are bundled locally and decoded as their gallery cards are composed; no network image fetch is needed.
- Fresh installs see a four-step welcome flow before the existing animated intro: language, Home preset, first guest, essential preferences, and a summary. Existing installs with saved settings skip it.
- The selected first guest greets the user on Home; tapping the companion rotates through Miku, Teto, Neru and Gumi. Their small motions and short context-aware reactions continue while music plays or the player is idle.

## Assets and filtering

The uploaded archive contained 185 image files. This patch keeps **102** selected general-use illustrations after a visual review. Obvious non-character scenes, unrelated/unclear characters, suggestive/explicit framing, low-value text/landscape images, and redundant crops were excluded. The gallery is a visual curation, not a formal rights audit.

**Important rating limitation:** the supplied ZIP contained image files and source post IDs, but not Danbooru's rating metadata or API records. Therefore the G label in this build means a local visual-screening choice, not a verified Danbooru rating. The interface includes a confirmation-gated S lane, but it is intentionally empty in this build: the borderline candidates were not shipped because their source ratings, artist permissions, and age/context suitability could not be established. No Q or E content is included.

The 102 gallery images are converted to WebP with a maximum long edge of 896 px at quality 78. The gallery pack is approximately 5.7 MiB, instead of bundling the original 176 MiB archive. The original four square/transparent guest stickers remain separate and continue to serve the compact Home and golden-bubble UI.

Selected Danbooru post IDs:

```text
12540067, 12540069, 12540152, 12544943, 12549133, 12549719, 12553917, 12555362, 12555962, 12556069, 12556111, 12556330, 12557189, 12557276, 12557300, 12558280, 12564379, 12564387, 12565832, 12568170, 12570002, 12571128, 12577726, 12583508, 12587641, 12590494,
12606147, 12619361, 12626978, 12654656, 12661132, 12664890, 12671472, 12681818, 12682047, 12690603, 12695206, 12699759, 12701691, 12710163, 12713377, 12722525, 12739141, 12745109, 12745256, 12766941, 12770434, 12773064, 12773510, 12774050, 12776380, 12776749,
12777191, 12777271, 12777291, 12777320, 12778507, 12779594, 12780082, 12780683, 12780700, 12780707, 12780738, 12780784, 12782757, 12782807, 12782841, 12783024, 12783075, 12783094, 12783119, 12783266, 12784018, 12784068, 12784083, 12784160, 12784186, 12784200,
12785299, 12785302, 12785327, 12785454, 12785683, 12786154, 12786231, 12786570, 12786573, 12788685, 12789270, 12789953, 12790471, 12790522, 12792132, 12792341, 12792376, 12794326, 12796015, 12796429, 12797081, 12798288, 12798371, 12798694
```

Each image resource is named `vocaloid_art_<post-id>.webp`; tapping it opens `https://danbooru.donmai.us/posts/<post-id>`.

The S lane is implemented as an opt-in placeholder. No sensitive samples from the archive are distributed.

## Copyright and redistribution

The ZIP supplied by the user contained image files but no artist, source-license, permission, or rating metadata. Danbooru's post IDs provide provenance and a route to the source; they do **not** establish that the images are public domain, Creative Commons, or cleared for redistribution. Several images visibly retain artist marks/watermarks. Check the artist's terms, source post, and actual Danbooru rating before publishing or distributing a public APK. The current app labels are local review categories, not a substitute for Danbooru metadata. Remove any asset whose license does not permit the intended use, or replace it with artwork licensed for redistribution.


## Legacy mascot cleanup

The previous generic mascot resource files are not referenced by the updated Kotlin source. The patch includes `cleanup_legacy_mascots.sh` and `cleanup_legacy_mascots.ps1` to remove the old `anime_*.webp` and `track_fusion_mascot.webp` files from `drawable-nodpi` after the overlay is extracted.
