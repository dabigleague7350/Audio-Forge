# Audio Forge patch summary

This patch updates the Android project for the existing GitHub Actions `patch.zip` workflow.

## Changes

- Replaces the Aurora, Metro, Dark Aero, and Technozen placeholder backdrops with the 10 supplied reference wallpapers for each theme (40 images total). Metro remains free of added bubbles/gloss; the other looks retain subtle glass/touch effects.
- Reworks Home album shelves into a neat, horizontally scrollable two-tile mosaic with variable tile sizes, readable image scrims, and preserved album tap/long-press actions.
- Combines the Home greeting and anime mascot into one contained row, preserving the mascot's tap-to-speak behavior.
- Removes the Home "Play it again" shelf.
- Removes Sleep and Decades from the Now Playing bottom navigation while leaving the Home shortcuts unchanged.
- Sets the Now Playing title text to the theme's explicit `onSurface` colour for contrast.
- Holds the launch screen on a plain background and keeps the library hidden until the startup storage permission request is resolved; the intro sound and bubble animation then begin through a permission-gated handoff.
- Updates the four theme descriptions in Settings to reflect the supplied image sets.

## Validation

- Confirmed all 40 wallpaper resource references have matching image files.
- Performed source delimiter checks and searched for obsolete album-scatter and removed Now Playing navigation references.
- The local `assembleGithubRelease` build could not run: the Gradle wrapper needs Gradle 8.14.3 from `services.gradle.org`, which was unreachable in this environment. Run the repository's GitHub Actions workflow to perform the online build.
