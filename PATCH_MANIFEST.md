# Combined patch manifest — Stages 1–9

Verified repository base: `7ee89e6e3e0b081836035fdcc006e6e90d3ab745`

| Archive entry | Stage | Bytes | SHA-256 |
|---|---:|---:|---|
| `android/app/src/main/java/com/biasnil/audioforge/ui/MotionTokens.kt` | 1 | 3711 | `98942e97234857d2c6d510b0d7af4fdc49b007ce8b19598acd47ab0ad4156179` |
| `android/app/src/main/java/com/biasnil/audioforge/ui/MiniPlayerBar.kt` | 2 | 12768 | `d39832e78619088e3b23017a3820c3949724b6b744a0b30f5e96e4a4f478a975` |
| `android/app/src/main/java/com/biasnil/audioforge/ui/AeroDock.kt` | 2 | 9552 | `9b6394c6e569ab89716c9bff17b9f85816db499e9dc287275f1f02a160513177` |
| `.trackfusion_stage8_installer.sh` | 3–8 | 83510 | `7c9aaba87b396229f4ff30b85c31905240ca74692d3abec1edd3c8cea49047f4` |
| `.trackfusion_stage9_reduced_motion.py` | 9 | 6330 | `3e957f7d9c113e893c1161e587690e42aa99a9a25c38baf792e1c7cb52e0d610` |
| `cleanup_unused.sh` | 1–9 | 1469 | `bd2a94d4b5d70e09ea11da1201265f4e8907592e57d13e0d711e641a38284e12` |
| `README.md` | 1–9 | 4111 | `02da8312fe3cdc8a18b8b8170de0d5f200cce5f688258de353255b1a118bbbbd` |
| `PATCH_MANIFEST.md` | 1–9 | — | — (manifest does not self-hash) |

## Supersession and dependencies

- Stage 1's old full-tree installer is intentionally not included; its token file is baseline-identical and the later project sources already contain its functional changes.
- Stage 3's `MixedScenes.kt` is superseded by Stage 4. The Stage 6 installer embeds Stage 4 and recognizes the known original-main / Stage 3 / Stage 4 variants.
- Stage 5, Stage 6, Stage 7 and Stage 8 installers are embedded cumulatively in Stage 8's runner.
- Stage 9 runs only after Stage 8 and checks the reduced-motion provider and crossfade call.

The Stage 8/9 installer is guarded, fail-closed on unknown source shapes, and idempotent after completion.
