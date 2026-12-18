# Track Fusion — Combined Patch (Patch 1 + Patch 2 + wallpaper downloader)

This ZIP is the single merged overlay. It includes the work from Patch 1 and Patch 2; where both patches touched the same Kotlin file, the later and more complete Patch 2 implementation is used. The video-import additions extend that combined source.

1. Start from the fresh `Audio-Forge-main` ZIP supplied in this conversation (or a feature branch based on that same `main`).
2. Create a feature branch, for example `feature/track-fusion-combined-pass`. Do not apply this to `main` directly.
3. Put this file, named exactly `patch.zip`, in the repository root and commit it to the feature branch.
4. Open **Actions → Build APK → Run workflow** on that feature branch. The existing workflow unpacks `patch.zip`, commits and pushes the resulting source files, removes the ZIP, and builds the GitHub flavor.
5. Check the Actions result, install the APK, and test wallpaper downloading with a short video link you are allowed to use. If the build passes, open a pull request into `main` and review the diff before merging.

The workflow does not create the pull request automatically. Create it after the build succeeds.

## Important

- Apply this combined ZIP once. Do not apply Patch 1 or Patch 2 separately before or after it.
- The built-in video downloader is available in the GitHub flavor, using the yt-dlp/FFmpeg packages already isolated in `android/app/src/github`. The Play flavor has a no-op stand-in, matching the repository's existing policy separation for its link downloader.
- Wallpaper downloads are saved into `Movies/Track Fusion Wallpapers/` and applied to Track Fusion's in-app Now Playing background (global or current-album assignment). This is not an Android home-screen `WallpaperService`.
- The catalogue search UI still fetches YouTube results. For other providers, paste a direct page/video URL into **Download a video wallpaper**; yt-dlp supports many extractors, but site support can change or fail. The in-app supported-sites link opens yt-dlp's current extractor list.
- Only download clips you own or have permission to use. Some services require sign-in, region access, or do not permit downloading; the importer does not bypass DRM or access controls.
