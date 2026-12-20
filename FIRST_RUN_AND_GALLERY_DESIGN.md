# First-run, guests and gallery behavior

## First-run setup

`AudioForgeApp` shows `FirstRunSetupWizard` while `onboardingVersion < CURRENT_ONBOARDING_VERSION` (currently 4). This is deliberately separate from the legacy `onboardingComplete` boolean. Older builds decoded that boolean with a `true` default for existing settings files, which made the previous wizard disappear on upgrade. The version key defaults to 0, so users upgrading from those builds see the corrected setup once.

The four pages are:

1. **Language** — system default or one of the app's supported languages. Selecting Arabic enables the mirrored layout by default.
2. **Home** — Minimal, Balanced or Playful preset, plus first greeting guest.
3. **Essentials** — local music, guest presence/rotation/motion/reactions, UI sounds, mirrored layout and crossfade.
4. **Review** — confirms choices before entering the existing animated intro.

Completion writes preferences through `AppStore`, flushes them before a possible language recreation, and then allows the existing intro/app content to render. Settings provides **Replay welcome setup**, which resets only the setup version; it does not clear the music library or playlists.

## Guest behavior

Home has a larger tappable guest panel. Tapping advances the guest immediately; automatic rotation and motion/reactions can each be disabled independently. Playback increases the sway. The golden-bubble fanfare uses original source art for Miku and Teto. Neru and Gumi use color-and-initial identity badges because the supplied archive contains no separate solo portraits for them. The ensemble artwork is shown only as one complete gallery item.

## Gallery behavior

The Guests tab has All, Art, Memes, source-verified G and S filters. It uses locally bundled optimized images and `ContentScale.Fit` so each image remains whole. Tapping opens a larger preview and source-post link. Only the two source-verified General posts get the `SOURCE G` marker. Other archive images are marked by type or `SCREENED`; S remains empty because reliable S metadata was not present in the archive.
