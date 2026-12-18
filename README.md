# Track Fusion

A free music player for Android, with glass-and-bubbles looks and three rhythm games that play on your own songs. No ads, no account and no subscription.

Track Fusion is a fork of [AudioForge](https://github.com/biasnil/Audio-Forge) by biasnil. It keeps AudioForge's player and adds a different look, a Clear mode, Home changes and the games below. It runs on **Android 10 or newer** (upstream needs Android 12), and it is built on GitHub Actions rather than on a developer machine.

| | |
|---|---|
| App name | Track Fusion |
| Version | 1.4.4 (`versionCode` 10) |
| Android | minSdk 29 (Android 10), targetSdk 36 |
| Package | `com.biasnil.audioforge` (unchanged from upstream) |
| Languages | Kotlin, Jetpack Compose |
| License | GPL-3.0 |

## What it does

### The player (from AudioForge)

It plays the music already on your phone and lets you organise it: songs, albums, artists, genres, folders and playlists, with crossfade, gapless playback, ReplayGain and volume up to 200%.

- A 10-band equalizer with presets, and a separate EQ for each output (speaker, headphones, car). Headphone correction uses AutoEq measurements, offline.
- Effects: bass, 3D surround, reverb, stereo width, karaoke (vocal removal and key change), mono and balance. Playback speed is a free slider from 0.25x to 4x, with an automatic slowed + reverb option below 1x.
- Synced lyrics from LRCLIB, Musixmatch or a local `.lrc` file, with a timing editor and `.lrc` export.
- A song editor (cut, trim and change the volume on the waveform), plus tag and cover editing.
- Smart playlists, Loved songs, play counts, `.m3u` import and export, a duplicate finder, A-B repeat and resume for long tracks.
- Offline genre detection with Google's YAMNet model, and key/BPM analysis for beat-matched crossfades.
- A Now Playing visualizer in the cover's colours, or a GIF or looping video behind each song. The sleep timer and a decade picker sit in the bar under Now Playing.
- Podcasts (search, subscribe, download), internet radio from Radio Browser, and free LibriVox audiobooks from the Internet Archive.
- Apple Music top songs and top albums, and top podcasts, by country. They are loaded only when you open the page, at most once a day.
- Eight home-screen widget styles, Android Auto, listening stats with a yearly recap, and a tab bar you can reorder.
- Clean up song names: finds names that look like video titles ("Artist - Title (Official Video)") and fixes them in one go.
- Buttons to find a song on Spotify, YouTube Music, YouTube, Apple Music, Deezer, SoundCloud, Bandcamp, TIDAL, Amazon Music, Genius, Last.fm or Discogs. An installed app opens in its own app; otherwise the website's search opens in the browser. Only the title and artist are sent, and only when you tap.
- **GitHub build only:** Download from link, built on yt-dlp. Only download what you have the right to.

### Looks

Settings -> Appearance has four main looks: **Classic**, **Aero**, **Aqua** and **Eco**. Aurora, Metro and Technozen are extra looks on top of them. Aqua, Aurora and Metro have day and night versions.

- Six theme packs set a colour and a look in one tap: Blue glass, Sunset, Deep sea, Canopy, Neon and Arctic.
- Colours: the app's own blue, Material You (Android 12+), or a colour you pick.
- Colours follow the cover of the playing song, and Classic can add a colourful background in the cover's colour.
- Neo light is a lighting pass laid over any look, with its own strength slider.
- Background bubbles can be Off, Calm or Classic. Popped bubbles are counted in Settings. About 1 pop in 100 is golden and brings out one of six anime characters; about 1 golden bubble in 30 brings a rare one. Both can be switched off.
- Interface sounds are soft chimes, a click on the navigation bar and bubble pops. They use the media volume, never take audio focus and are ducked while music plays. A bubble intro plays when the app starts.
- Other options: mirror layout, pure black dark mode, hiding track numbers in song names, and three album layouts (large covers, small covers, list).

### Clear mode

A small circled button follows you at the bottom left of every page. Tap it and the lists, tab bar and mini player slide away, leaving only the background for you to touch. The circle becomes a line; tap the line to return to the page you were on. Time-synced lyrics can show at the bottom while you are in Clear mode (Settings -> Appearance).

### Rhythm games

Three games share one start page. Play a song first (it must be at least 20 seconds long and not radio), or try the test song, Audacity, which comes with the app. The song is analysed once before the game starts, so every bubble is planned ahead and the song plays normally.

| Game | How it plays |
|---|---|
| **Bubbles Beat** | Glass bubbles bloom on the music. Tap each one as its ring closes. |
| **Tiles Beat** | Bubbles fall down four lanes. Tap the lane as the ring reaches the pad; long notes are holds, and chords can arrive together on harder settings. |
| **Bubbles Orbit** | Steer a shell around a ring. Bubbles drift in from the edge and reach the ring on the beat; point at where each one lands to catch it. Fast passages come as a quick sweep. |

The start page has:

- Difficulty: Easy, Normal or Hard.
- Notes follow: Mix, Melody or Rhythm. Mix listens to bass, chords, melody and highs separately. This is frequency-band detection, not stem separation.
- Sound timing, to move the sound against the ring. Bluetooth usually needs a later setting.
- A lyrics switch and your best score, combo and rank.

Each hit scores 300, 100 or 50 depending on how close it is to the beat, or a Miss. Combos raise your points, and the rank runs from SS down to D. A results card follows each song. Settings -> Games & extras has switches for the score bar, hit labels and results card, and a button to reset your best score.

### Home

Home opens with a greeting and Shuffle all, then quick-play mixes (Quick mix, Surprise me, Loved mix, Fresh finds, Hidden gems, Genre roulette), shelves of albums and artists, Browse by genre chips, and a Game Studio card for the three games. A small anime mascot beside the greeting is optional. Home layout switches are in Settings -> Games & extras.

## Installing

APKs come from the **Build APK** GitHub Actions workflow, not from releases.

1. In the repository, open Actions -> Build APK -> Run workflow.
2. Choose `release` (smoother and faster, the default) or `debug` (a fallback if release fails).
3. When the run finishes, download the `AudioForge-android10-release` (or `-debug`) artifact, unzip it and install the APK.

Without `android/keystore.properties`, release builds are signed with the debug key so they still install. The in-app update check is switched off in this fork, so install new builds by hand.

### Applying a patch

If a `patch.zip` is in the repository root when the workflow runs, it is unzipped over the project, deleted, and the result is committed ("Android 10 port") and pushed before the build starts. Paths inside `patch.zip` are relative to the repository root.

### Building on your own computer

You need JDK 17 and the Android SDK (platform 36).

```
cd android
./gradlew assembleGithubRelease
```

The APK ends up in `android/app/build/outputs/apk/github/release/`. There are two flavors:

- `github` includes Download from link.
- `play` leaves it out, because Google Play doesn't allow it. `./gradlew bundlePlayRelease` makes the `.aab`.

To sign with your own key, copy `android/keystore.properties.example` to `android/keystore.properties` and fill it in. Per-version changes inherited from AudioForge are in [android/CHANGELOG.md](android/CHANGELOG.md).

The YAMNet model (`app/src/main/assets/yamnet.tflite`) is committed to the repository. `android/scripts/fetch_yamnet.sh` downloads it again and checks its SHA-256.

## Repository layout

```
android/      the Track Fusion app (Kotlin, Jetpack Compose)
.github/      the Build APK workflow
common/       upstream's desktop core (not built by this fork's workflow)
qt_player/    upstream's desktop interface (not built by this fork's workflow)
ios/          upstream's iPhone app (not built by this fork's workflow)
resources/    upstream's desktop resources
```

Inside `android/app/src/main/java/com/biasnil/audioforge/`, `ui/` holds the screens, looks and games, `audio/` the effects and note analysis, `playback/` the player and its service, `data/` the library and settings, and `lyrics/` the lyrics code.

## Permissions and network

- Music permission (`READ_MEDIA_AUDIO`, or the older storage permission on Android 12 and below). Folders you add through the folder picker don't need it.
- Internet, for lyrics (LRCLIB, Musixmatch), cover lookups (Apple, Deezer), podcasts, radio, charts and free audiobooks.
- A media-playback foreground service and a wake lock, so music keeps playing with the screen off.

Listening stats, play counts and your best game scores stay on the phone.

## Translations

The player is translated into English, Français, 简体中文, 繁體中文, العربية, Русский, Español, Português, Deutsch and Italiano. Most of the newer screens (the games, looks and Games & extras) are written in English in the code and aren't translated yet.

## Credits and license

Track Fusion is free software under the [GNU General Public License v3.0](LICENSE). It is based on [AudioForge](https://github.com/biasnil/Audio-Forge) by biasnil. Download from link is adapted from Media Downloader Toolkit and uses yt-dlp. Genre detection uses Google's YAMNet through LiteRT. The libraries it uses keep their own licences, listed in Settings -> About -> Acknowledgements.
