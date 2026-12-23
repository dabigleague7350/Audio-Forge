package com.biasnil.audioforge.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Playlist(
    val id: String,
    val name: String,
    val trackUris: List<String>,
    /** Your own cover (file name in files/PlaylistCovers); null = a grid of its album covers. */
    val coverFile: String? = null,
)

/** One video assigned to a set of songs (the desktop's WallpaperEntry). */
data class WallpaperEntry(val id: String, val videoUri: String, val trackUris: List<String>)

/** Light/dark: following the phone (System), or fixed. */
enum class Appearance { System, Light, Dark }

/** Settings -> Appearance -> Colours: the app's blue, the wallpaper's (Material You), or a chosen accent. */
enum class ColourStyle { AudioForge, MaterialYou, Custom }

/** Albums tab: big covers (two across), small covers (three or more across), or a list. */
enum class AlbumLayout { Grid, SmallGrid, List }

/** Effects page -> 3D Surround: headphone virtualization, sized like the space it imitates. */
enum class SurroundPreset { Off, Room, Hall, Stadium }

/** Effects page -> Reverb, separate from (and stacking with) the surround. */
enum class ReverbPreset { Off, SmallRoom, LargeRoom, Hall, Plate }

/** Everything the app remembers between launches (the desktop's AudioForge.ini). */
data class AppSettings(
    val appearance: Appearance = Appearance.System,
    /** Dark mode on true black (OLED); off = a soft dark grey. On by default: the look until now. */
    val pureBlack: Boolean = true,
    val colourStyle: ColourStyle = ColourStyle.AudioForge,
    /** ColourStyle.Custom's accent (ARGB), one of ui.theme.ACCENT_SWATCHES. */
    val accentColor: Int = DEFAULT_ACCENT,
    val includePhoneLibrary: Boolean = true,
    /** Tree URIs of added folders (read permission is persisted for each). */
    val folders: List<String> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    /** Your rule-based playlists (the built-in smart lists are SmartPlaylist.BUILT_IN). */
    val smartPlaylists: List<SmartPlaylist> = emptyList(),
    /** Names of hidden LibraryTab entries. */
    val hiddenTabs: Set<String> = emptySet(),
    /** The tabs in the tab bar, in order (see TabBar.kt); null = not chosen yet, the first visible ones. */
    val tabBar: List<String>? = null,
    /** 0-200: above 100 is the desktop's volume boost. */
    val volumePercent: Int = 100,
    val replayGainEnabled: Boolean = true,
    val crossfadeEnabled: Boolean = false,
    /** MediaMonkey's Auto-DJ: when the queue is about to run out, add songs like the current one. */
    val autoDj: Boolean = false,
    val crossfadeSeconds: Int = 5,
    val eqEnabled: Boolean = false,
    /** One per band, see EqualizerSettings.FREQUENCIES_HZ. */
    val eqBandGainsDb: List<Float> = List(EQ_BAND_COUNT) { 0f },
    val eqPostGainDb: Float = 0f,
    /** Equalizer -> "A separate EQ for each device": [deviceSounds] is swapped in when the output changes. */
    val deviceSoundEnabled: Boolean = false,
    /** By OutputDevice.key, in the order first seen. */
    val deviceSounds: Map<String, DeviceSound> = emptyMap(),
    // Effects page.
    /** 0 = off, up to ToneParams.MAX_BASS_BOOST_DB. */
    val bassBoostDb: Float = 0f,
    /** More bass and treble the lower the phone's volume (the equal-loudness contours). */
    val loudnessEnabled: Boolean = false,
    /** Turns peaks down smoothly instead of clipping them (matters above 100% volume). */
    val limiterEnabled: Boolean = true,
    /** Karaoke: 0-100, how much of the voice in the middle is taken out; 0 = off. */
    val karaokeVocalRemovalPercent: Int = 0,
    /** Karaoke: the key change in semitones, without changing the speed. */
    val karaokeKeySemitones: Int = 0,
    /** Both ears get the same mix. */
    val monoAudio: Boolean = false,
    /** -100 (left only) .. 0 .. 100 (right only). */
    val balancePercent: Int = 0,
    /** Podcasts: every pause is skipped. */
    val skipSilencePodcasts: Boolean = false,
    /** Songs: only the silence before the first sound and in the last seconds (never mid-song). */
    val skipSilenceSongs: Boolean = false,
    /** Android 14+: send music to a USB DAC untouched (see BitPerfectOutput). */
    val bitPerfectUsb: Boolean = false,
    /** AutoEq headphone correction; null = off. A copy, so it keeps working if the bundled list changes. */
    val headphoneCorrection: HeadphoneProfile? = null,
    val surroundPreset: SurroundPreset = SurroundPreset.Off,
    /** 0-100: how much of the virtual room is mixed in. */
    val surroundAmountPercent: Int = 50,
    /** 0-200: 0 = mono, 100 = unchanged. */
    val stereoWidthPercent: Int = 100,
    val reverbPreset: ReverbPreset = ReverbPreset.Off,
    /** 0-100: dry/wet balance. */
    val reverbMixPercent: Int = 30,
    /** Lets Android's own spatial audio process the music (only shown where supported); off while 3D Surround is on. */
    val androidSpatialAudio: Boolean = true,
    /** Encrypted with a key in the Android Keystore -- see SecretBox. */
    val musixmatchKeyEncrypted: String = "",
    val videoWallpaperEnabled: Boolean = true,
    /** Now Playing: a waveform that fills as the song plays instead of the plain slider (local songs under 10 minutes). */
    val waveformSeekBar: Boolean = true,
    /** The app's colours follow the cover of the song that is playing. */
    val coverColours: Boolean = true,
    /**
     * Album vibe: the whole look changes itself with the album that is playing -- its accent, the glow
     * behind the lists and the tint of the background bubbles -- with no setting to touch per song.
     */
    /** The Frutiger Aero look: a glossy sky behind the app with floating bubbles and sparkles. */
    val frutigerAero: Boolean = true,
    /** The Aqua look: an underwater world. */
    val aquaLook: Boolean = false,
    /** One of the four extra Frutiger looks on top of Aero: 0 none, 1 Aurora, 2 Metro, 3 Dark Aero, 4 Technozen. */
    val extraLook: Int = 0,
    /** The Eco look: green hills, wind turbines and a blue sky. */
    val ecoLook: Boolean = false,
    /** How many bubbles have been popped (every 100th pop plays the fanfare). */
    val bubblesPopped: Int = 0,
    /** How many golden bubbles (1 pop in 100) have been popped. */
    val goldenBubbles: Int = 0,
    /** Golden bubbles that turned out to be the rare character (about 1 in 30). */
    val rareFinds: Int = 0,
    /** Lets the rare Anime Character show up in the golden fanfare (1 in 30). */
    val rareGirlEnabled: Boolean = true,
    /** Beat Bubbles (the osu!-style minigame): the best score, the longest combo and the best rank so far. */
    val beatBestScore: Int = 0,
    val beatBestCombo: Int = 0,
    val beatBestRank: String = "",
    /** Beat Bubbles: the score, combo and accuracy bar at the top of Clean screen. */
    val beatShowHud: Boolean = true,
    /** Beat Bubbles: 300 / 100 / 50 / Miss flashing where a bubble was hit. */
    val beatShowJudgement: Boolean = true,
    /** Beat Bubbles: the results card at the end of a song. */
    val beatResultCard: Boolean = true,
    /** 0 slow, 1 normal, 2 fast. */
    val beatApproach: Int = 1,
    /** Beat Bubbles difficulty: 0 Easy (only the main tune, slow rings, big bubbles), 1 Normal, 2 Hard (every beat and note). */
    val beatDifficulty: Int = 0,
    /** Beat Bubbles: nudges the music against the ring, in ms (+ = later), for phones and headphones with a lag of their own. */
    val beatSyncMs: Int = 0,
    /** Extra wait before a Beat Bubbles bubble appears, in ms (0..800). */
    val beatBubbleDelayMs: Int = 350,
    /** Which notes the bubbles follow: 0 lead, 1 backing, 2 both. */
    val beatTuneFocus: Int = 2,
    /** Beat Bubbles note density: 0 sparse, 1 normal, 2 dense. */
    val beatDensity: Int = 1,
    /** Background bubbles of the glass looks: 0 off, 1 calm, 2 classic. */
    val bubbleLook: Int = 1,
    /** The anime mascot beside the greeting on Home. */
    val animeMascot: Boolean = true,
    /** Legacy onboarding completion flag. New builds use onboardingVersion for upgrade-safe gating. */
    val onboardingComplete: Boolean = false,
    /** Which vocal-synth guest greets the user first; tapping the Home companion still rotates the cast. */
    val mascotFavorite: String = "Miku",
    /** New-user welcome flow version. A versioned gate also appears on upgrades from older mascot patches. */
    val onboardingVersion: Int = 0,
    /** Companion presentation preferences. */
    val mascotAutoRotate: Boolean = true,
    val mascotMotion: Boolean = true,
    val mascotReactions: Boolean = true,
    /** Music services behind Find missing info / covers: Apple (iTunes), Deezer and MusicBrainz, each on or off. */
    val lookupApple: Boolean = true,
    val lookupDeezer: Boolean = true,
    val lookupMusicBrainz: Boolean = true,
    /** TheAudioDB (free, no key): a genre source for Find missing info. */
    val lookupAudioDb: Boolean = true,
    /** Home: the Beat Bubbles card with the preview song. */
    val homeBeatCard: Boolean = false,
    /** Home: the row of shortcuts to the library tabs. */
    val homeBrowseChips: Boolean = true,
    /** Frutiger looks: a "Clean screen" button on Home hides every button so only the bubbles are left to pop. */
    val cleanScreenButton: Boolean = true,
    /**
     * Clear mode (the Clear button) plays the playing song's live wallpaper instead of the look's own
     * background, so the cleared screen is the song itself: its video when it has one, its cover with
     * a slow drift when it has not.
     */
    val clearLiveWallpaper: Boolean = true,
    /** Clear mode and the minigames: the song's time-synced lyrics at the bottom (can be hidden). */
    val cleanLyrics: Boolean = true,
    /** Soft glassy sound effects: pages opening and closing, tabs, popping bubbles. */
    val uiSounds: Boolean = true,
    /** Duck interface chimes while a song is playing; gameplay feedback has its own quieter mix. */
    val uiSoundsMuteWhilePlaying: Boolean = true,
    /** The glass looks' sky takes on the chosen accent (a custom colour, Material You or the playing cover's). */
    val skyTint: Boolean = false,
    /** Below 1x: tape-style slow-down (the pitch drops too) and a reverb that grows the slower it gets. */
    val slowedReverb: Boolean = true,
    /** A cover-coloured glow behind the library screens. */
    val colourfulBackground: Boolean = true,
    /**
     * Round 9: mirror the whole interface, left to right, whatever the language is. Arabic and Hebrew
     * phones used to get this for free (and had their English words cut off doing it); now it is a
     * switch, so a left-handed layout is there when you want it and gone when you do not.
     */
    val mirrorLayout: Boolean = false,
    /**
     * Round 8: Neo, done properly. Not a theme and not a background any more -- a lighting pass drawn
     * over the look that is on: soft volumetric shafts, drifting caustics and a slow specular sweep.
     * One GPU shader on Android 13+, the same light drawn on the canvas on Android 10 to 12.
     */
    val neoLight: Boolean = true,
    /** How strong the ray-traced light is, 0..100 (a slider in Settings -> Appearance -> Special themes). */
    val neoLightPercent: Int = 60,
    /** How many rays, reflections and flare ghosts are traced: 0 Low, 1 Medium, 2 High, 3 Ultra. */
    val rayQuality: Int = 1,
    /** Song rows: 0 compact, 1 comfortable, 2 large. */
    val rowSize: Int = 1,
    /** Album pages: the song's number in front of each row. */
    val showTrackNumbers: Boolean = true,
    /** "01 - Intro" is shown as "Intro". */
    val stripTrackNumbers: Boolean = true,
    /** The screen stays on while Now Playing is open. */
    val keepScreenOn: Boolean = false,
    /** 0-100; 100 = fully visible. */
    val videoWallpaperOpacityPercent: Int = 100,
    /** Now Playing: how big the song's video plays in the cover area. 0 = the cover's size, 100 = as big as the room allows. */
    val videoWallpaperSizePercent: Int = 100,
    /** Now Playing: the buttons of the row under the controls, in order (see NowPlayingExtras); null = the default set. */
    val nowPlayingExtras: List<String>? = null,
    /** Used when the playing song has no wallpaper of its own; "" = none. */
    val globalWallpaperUri: String = "",
    val wallpapers: List<WallpaperEntry> = emptyList(),
    /** Phone-library folders whose songs are hidden (Track.folderKey values; subfolders included). */
    val hiddenFolders: Set<String> = emptySet(),
    /** Sleep timer: fade out over the last 30 s (10 s for "end of song"). */
    val sleepFadeOut: Boolean = true,
    /** Tracks of 10+ minutes continue where you stopped. */
    val rememberLongTrackPosition: Boolean = true,
    // Smart Options (need "Analyze Your Songs' Key and BPM" to have run once).
    val analysisCompleted: Boolean = false,
    /** Same-album songs play gapless, crossfades start at the real fade-out, silence is skipped. */
    val smartTransitions: Boolean = false,
    /** The next song's tempo is matched and its beats lined up during a crossfade. */
    val beatMatchedCrossfade: Boolean = false,
    /** Smart shuffle puts songs in compatible keys and similar tempos next to each other. */
    val harmonicShuffle: Boolean = false,
    /** The synced lyric line being sung, in place of the artist on the lock screen and Android Auto. */
    val lyricsOnNowPlaying: Boolean = false,
    /** Settings -> About: look for a newer Android release on GitHub at most once a day. */
    val autoUpdateCheck: Boolean = true,
    val lastUpdateCheckMs: Long = 0,
    /** The newest Android version the last check found ("" = this one is the newest). */
    val latestKnownVersion: String = "",
    /** Now Playing's visualizer look (Settings -> Visualizer). */
    val visualizerStyle: VisualizerStyle = VisualizerStyle.ClassicBars,
    /** GIFs / looping videos the visualizer shows instead of its style (see CustomMediaRepository). */
    val customMedia: List<CustomMediaEntry> = emptyList(),
    /**
     * Folders whose songs are podcasts: added folders (tree URIs) and
     * phone-library folders (Track.folderKey values, subfolders included).
     * Their songs only show in the Podcasts tab and are never analyzed.
     */
    val podcastFolders: Set<String> = emptySet(),
    /** Folders whose songs are audiobooks (added folders by tree URI, phone folders by folder key); see Audiobooks.kt. */
    val audiobookFolders: Set<String> = emptySet(),
    val albumLayout: AlbumLayout = AlbumLayout.Grid,
    /** Download from link: smart title detection and its rules (see TitleCleaner). */
    val titleRules: TitleRules = TitleRules(),
    /** Charts tab and Top Podcasts: the country ("" = the phone's), and which chart. */
    val chartCountry: String = "",
    val podcastChartCountry: String = "",
    val chartKind: ChartKind = ChartKind.Songs,
    /** Library: music under 5 seconds or over 15 minutes is left out (see isOutsideLengthLimits) ... */
    val skipShortAndLong: Boolean = true,
    /** ... unless the user added it by hand (track URIs; imported songs are added too). */
    val addedByHand: Set<String> = emptySet(),
) {
    // Round 11: none of these wait for a whole-library analysis any more. Each one is decided per song,
    // from that song's own numbers if it has them and from a plain, safe fallback if it does not (a
    // normal crossfade, an ordinary shuffle, nothing trimmed). Before, the switches sat greyed out behind
    // an analysis of every file on the phone -- hours of work and a flat battery -- so nobody ever got
    // to use them at all, which is exactly what happened here.
    val smartEnabled: Boolean get() = smartTransitions
    val beatMatchEnabled: Boolean get() = beatMatchedCrossfade && crossfadeEnabled
    val harmonicEnabled: Boolean get() = harmonicShuffle

    companion object {
        const val EQ_BAND_COUNT = 10
        /** The app's blue (iOS system blue). */
        const val DEFAULT_ACCENT = 0xFF0A84FF.toInt()
        const val MAX_VOLUME_PERCENT = 200
        const val MAX_STEREO_WIDTH_PERCENT = 200
        const val MAX_KEY_SEMITONES = 12
        val CROSSFADE_SECONDS_RANGE = 2..15
    }
}

/**
 * Settings + playlists, kept in memory as a [StateFlow] and saved to
 * files/audioforge.json on every change (Android's built-in org.json, so
 * no extra library).
 */
class AppStore(context: Context, private val scope: CoroutineScope) {

    private val file = File(context.filesDir, FILE_NAME)
    private val writeLock = Mutex()
    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    /** The pending save: settings are written once changes pause (a slider drag is one save, not hundreds). */
    private var saveJob: Job? = null

    fun update(transform: (AppSettings) -> AppSettings) {
        _settings.updateAndGet(transform)
        saveJob?.cancel()
        saveJob = scope.launch(Dispatchers.IO) {
            delay(SAVE_DELAY_MS)
            // Always writes the latest value, so writes finishing out of
            // order can't leave an older snapshot on disk.
            writeLock.withLock { write(_settings.value) }
        }
    }

    /** Saves any pending change now (when the app goes to the background, in case it's closed). */
    fun flush() {
        if (saveJob?.isActive != true) return
        saveJob?.cancel()
        saveJob = scope.launch(Dispatchers.IO) { writeLock.withLock { write(_settings.value) } }
    }

    private fun read(): AppSettings {
        if (!file.exists()) return AppSettings()
        return try {
            val root = JSONObject(file.readText())
            AppSettings(
                // Older versions only had a dark-theme switch.
                appearance = Appearance.entries.firstOrNull { it.name == root.optString("appearance") }
                    ?: if (root.has("darkTheme")) {
                        if (root.optBoolean("darkTheme", true)) Appearance.Dark else Appearance.Light
                    } else Appearance.System,
                pureBlack = root.optBoolean("pureBlack", true),
                colourStyle = ColourStyle.entries.firstOrNull { it.name == root.optString("colourStyle") }
                    ?: ColourStyle.AudioForge,
                accentColor = root.optInt("accentColor", AppSettings.DEFAULT_ACCENT),
                includePhoneLibrary = root.optBoolean("includePhoneLibrary", true),
                tabBar = root.optJSONArray("tabBar")?.toStringList(),
                folders = root.optJSONArray("folders").toStringList(),
                playlists = root.optJSONArray("playlists").toObjects().map { obj ->
                    Playlist(
                        id = obj.getString("id"),
                        name = obj.optString("name"),
                        trackUris = obj.optJSONArray("tracks").toStringList(),
                        coverFile = obj.optString("coverFile").ifEmpty { null },
                    )
                },
                smartPlaylists = root.optJSONArray("smartPlaylists").toObjects().map(::readSmartPlaylist),
                // "Tracks" is now Songs, which can't be hidden.
                hiddenTabs = root.optJSONArray("hiddenTabs").toStringList().toSet() - "Tracks",
                sleepFadeOut = root.optBoolean("sleepFadeOut", true),
                rememberLongTrackPosition = root.optBoolean("rememberLongTrackPosition", true),
                analysisCompleted = root.optBoolean("analysisCompleted", false),
                smartTransitions = root.optBoolean("smartTransitions", false),
                beatMatchedCrossfade = root.optBoolean("beatMatchedCrossfade", false),
                harmonicShuffle = root.optBoolean("harmonicShuffle", false),
                lyricsOnNowPlaying = root.optBoolean("lyricsOnNowPlaying", false),
                autoUpdateCheck = root.optBoolean("autoUpdateCheck", true),
                lastUpdateCheckMs = root.optLong("lastUpdateCheckMs", 0),
                latestKnownVersion = root.optString("latestKnownVersion", ""),
                visualizerStyle = VisualizerStyle.entries.firstOrNull { it.name == root.optString("visualizerStyle") }
                    ?: VisualizerStyle.ClassicBars,
                customMedia = root.optJSONArray("customMedia").toObjects().map { obj ->
                    CustomMediaEntry(
                        id = obj.getString("id"),
                        uri = obj.optString("uri"),
                        isVideo = obj.optBoolean("video", false),
                        round = obj.optBoolean("round", true),
                        spin = obj.optBoolean("spin", true),
                        trackUris = obj.optJSONArray("tracks").toStringList(),
                        global = obj.optBoolean("global", false),
                    )
                },
                podcastFolders = root.optJSONArray("podcastFolders").toStringList().toSet(),
                audiobookFolders = root.optJSONArray("audiobookFolders").toStringList().toSet(),
                albumLayout = AlbumLayout.entries.firstOrNull { it.name == root.optString("albumLayout") } ?: AlbumLayout.Grid,
                titleRules = root.optJSONObject("titleRules")?.let(::readTitleRules) ?: TitleRules(),
                skipShortAndLong = root.optBoolean("skipShortAndLong", true),
                addedByHand = root.optJSONArray("addedByHand").toStringList().toSet(),
                chartCountry = root.optString("chartCountry", ""),
                podcastChartCountry = root.optString("podcastChartCountry", ""),
                chartKind = ChartKind.entries.firstOrNull { it.name == root.optString("chartKind") && it != ChartKind.Podcasts }
                    ?: ChartKind.Songs,
                volumePercent = root.optInt("volumePercent", 100).coerceIn(0, AppSettings.MAX_VOLUME_PERCENT),
                replayGainEnabled = root.optBoolean("replayGainEnabled", true),
                crossfadeEnabled = root.optBoolean("crossfadeEnabled", false),
                autoDj = root.optBoolean("autoDj", false),
                crossfadeSeconds = root.optInt("crossfadeSeconds", 5).coerceIn(AppSettings.CROSSFADE_SECONDS_RANGE),
                eqEnabled = root.optBoolean("eqEnabled", false),
                eqBandGainsDb = root.optJSONArray("eqBandGainsDb").toFloatList(AppSettings.EQ_BAND_COUNT),
                eqPostGainDb = root.optDouble("eqPostGainDb", 0.0).toFloat(),
                headphoneCorrection = root.optJSONObject("headphoneCorrection")?.let(::readHeadphoneProfile),
                bassBoostDb = root.optDouble("bassBoostDb", 0.0).toFloat().coerceIn(0f, 12f),
                loudnessEnabled = root.optBoolean("loudnessEnabled", false),
                limiterEnabled = root.optBoolean("limiterEnabled", true),
                karaokeVocalRemovalPercent = root.optInt("karaokeVocalRemovalPercent", 0).coerceIn(0, 100),
                monoAudio = root.optBoolean("monoAudio", false),
                balancePercent = root.optInt("balancePercent", 0).coerceIn(-100, 100),
                skipSilencePodcasts = root.optBoolean("skipSilencePodcasts", false),
                skipSilenceSongs = root.optBoolean("skipSilenceSongs", false),
                bitPerfectUsb = root.optBoolean("bitPerfectUsb", false),
                karaokeKeySemitones = root.optInt("karaokeKeySemitones", 0)
                    .coerceIn(-AppSettings.MAX_KEY_SEMITONES, AppSettings.MAX_KEY_SEMITONES),
                deviceSoundEnabled = root.optBoolean("deviceSoundEnabled", false),
                deviceSounds = root.optJSONArray("deviceSounds").toObjects().mapNotNull { obj ->
                    val kind = OutputKind.entries.firstOrNull { it.name == obj.optString("kind") } ?: return@mapNotNull null
                    DeviceSound(
                        device = OutputDevice(kind, obj.optString("productName")),
                        eqEnabled = obj.optBoolean("eqEnabled", false),
                        eqBandGainsDb = obj.optJSONArray("eqBandGainsDb").toFloatList(AppSettings.EQ_BAND_COUNT),
                        eqPostGainDb = obj.optDouble("eqPostGainDb", 0.0).toFloat(),
                        headphoneCorrection = obj.optJSONObject("headphoneCorrection")?.let(::readHeadphoneProfile),
                    )
                }.associateBy { it.device.key },
                surroundPreset = SurroundPreset.entries.firstOrNull { it.name == root.optString("surroundPreset") }
                    ?: SurroundPreset.Off,
                surroundAmountPercent = root.optInt("surroundAmountPercent", 50).coerceIn(0, 100),
                stereoWidthPercent = root.optInt("stereoWidthPercent", 100).coerceIn(0, AppSettings.MAX_STEREO_WIDTH_PERCENT),
                reverbPreset = ReverbPreset.entries.firstOrNull { it.name == root.optString("reverbPreset") }
                    ?: ReverbPreset.Off,
                reverbMixPercent = root.optInt("reverbMixPercent", 30).coerceIn(0, 100),
                androidSpatialAudio = root.optBoolean("androidSpatialAudio", true),
                musixmatchKeyEncrypted = root.optString("musixmatchKeyEncrypted", ""),
                videoWallpaperEnabled = root.optBoolean("videoWallpaperEnabled", true),
                waveformSeekBar = root.optBoolean("waveformSeekBar", true),
                coverColours = root.optBoolean("coverColours", true),
                clearLiveWallpaper = root.optBoolean("clearLiveWallpaper", true),
                frutigerAero = root.optBoolean("frutigerAero", true) ||
                    root.optBoolean("windows7Look", false) || root.optBoolean("aeroSeven", false),
                aquaLook = root.optBoolean("aquaLook", false),
                extraLook = when (val saved = root.optInt("extraLook", 0)) { 3 -> 2; 5 -> 1; 4 -> 4; 6 -> 6; 7 -> 7; in 0..2 -> saved; else -> 0 }, // Neo (5) and Dark Aero (3) are gone: fall back to Aurora / Metro
                ecoLook = root.optBoolean("ecoLook", false),
                bubblesPopped = root.optInt("bubblesPopped", 0).coerceAtLeast(0),
                goldenBubbles = root.optInt("goldenBubbles", 0).coerceAtLeast(0),
                rareFinds = root.optInt("rareFinds", 0).coerceAtLeast(0),
                rareGirlEnabled = root.optBoolean("rareGirlEnabled", true),
                beatBestScore = root.optInt("beatBestScore", 0).coerceAtLeast(0),
                beatBestCombo = root.optInt("beatBestCombo", 0).coerceAtLeast(0),
                beatBestRank = root.optString("beatBestRank", ""),
                beatShowHud = root.optBoolean("beatShowHud", true),
                beatShowJudgement = root.optBoolean("beatShowJudgement", true),
                beatResultCard = root.optBoolean("beatResultCard", true),
                beatApproach = root.optInt("beatApproach", 1).coerceIn(0, 3), // 3 Furious
                beatDifficulty = root.optInt("beatDifficulty", 0).coerceIn(0, 3), // 3 Extreme
                beatSyncMs = root.optInt("beatSyncMs", 0).coerceIn(-300, 300),
                beatBubbleDelayMs = root.optInt("beatBubbleDelayMs", 350).coerceIn(0, 800),
                beatTuneFocus = root.optInt("beatTuneFocus", 2).coerceIn(0, 3), // 3 Everything
                beatDensity = root.optInt("beatDensity", 1).coerceIn(0, 3),
                bubbleLook = root.optInt("bubbleLook", 1).coerceIn(0, 2),
                animeMascot = root.optBoolean("animeMascot", true),
                // Versioned separately from the legacy boolean so older installs see the updated setup once.
                onboardingComplete = root.optBoolean("onboardingComplete", false),
                mascotFavorite = root.optString("mascotFavorite", "Miku").takeIf { it in setOf("Miku", "Teto", "Neru", "Gumi") } ?: "Miku",
                onboardingVersion = root.optInt("onboardingVersion", 0).coerceAtLeast(0),
                mascotAutoRotate = root.optBoolean("mascotAutoRotate", true),
                mascotMotion = root.optBoolean("mascotMotion", true),
                mascotReactions = root.optBoolean("mascotReactions", true),
                lookupApple = root.optBoolean("lookupApple", true),
                lookupDeezer = root.optBoolean("lookupDeezer", true),
                lookupMusicBrainz = root.optBoolean("lookupMusicBrainz", true),
                lookupAudioDb = root.optBoolean("lookupAudioDb", true),
                homeBeatCard = root.optBoolean("homeBeatCardOptIn", false),
                homeBrowseChips = root.optBoolean("homeBrowseChips", true),
                cleanScreenButton = root.optBoolean("cleanScreenButton", true),
                cleanLyrics = root.optBoolean("cleanLyrics", true),
                uiSounds = root.optBoolean("uiSounds", true),
                uiSoundsMuteWhilePlaying = root.optBoolean("uiSoundsMuteWhilePlaying", true),
                skyTint = root.optBoolean("skyTint", false),
                slowedReverb = root.optBoolean("slowedReverb", true),
                colourfulBackground = root.optBoolean("colourfulBackground", true),
                mirrorLayout = root.optBoolean("mirrorLayout", false),
                neoLight = root.optBoolean("neoLight", true),
                neoLightPercent = root.optInt("neoLightPercent", 60).coerceIn(0, 100),
                rayQuality = root.optInt("rayQuality", 1).coerceIn(0, 3),
                rowSize = root.optInt("rowSize", 1).coerceIn(0, 2),
                showTrackNumbers = root.optBoolean("showTrackNumbers", true),
                stripTrackNumbers = root.optBoolean("stripTrackNumbers", true),
                keepScreenOn = root.optBoolean("keepScreenOn", false),
                videoWallpaperOpacityPercent = root.optInt("videoWallpaperOpacityPercent", 100).coerceIn(0, 100),
                videoWallpaperSizePercent = root.optInt("pictureSizePercent", 100).coerceIn(0, 100),
                nowPlayingExtras = root.optJSONArray("nowPlayingExtras")?.toStringList(),
                globalWallpaperUri = root.optString("globalWallpaperUri", ""),
                hiddenFolders = root.optJSONArray("hiddenFolders").toStringList().toSet(),
                wallpapers = root.optJSONArray("wallpapers").toObjects().map { obj ->
                    WallpaperEntry(
                        id = obj.getString("id"),
                        videoUri = obj.optString("videoUri"),
                        trackUris = obj.optJSONArray("tracks").toStringList(),
                    )
                },
            )
        } catch (e: Exception) {
            // A corrupt file shouldn't stop the app from starting.
            Log.w(TAG, "Couldn't read $FILE_NAME, starting with defaults", e)
            AppSettings()
        }
    }

    private fun write(settings: AppSettings) {
        val root = JSONObject()
            .put("version", 1)
            .put("appearance", settings.appearance.name)
            .put("pureBlack", settings.pureBlack)
            .put("colourStyle", settings.colourStyle.name)
            .put("accentColor", settings.accentColor)
            .put("sleepFadeOut", settings.sleepFadeOut)
            .put("rememberLongTrackPosition", settings.rememberLongTrackPosition)
            .put("analysisCompleted", settings.analysisCompleted)
            .put("smartTransitions", settings.smartTransitions)
            .put("beatMatchedCrossfade", settings.beatMatchedCrossfade)
            .put("harmonicShuffle", settings.harmonicShuffle)
            .put("lyricsOnNowPlaying", settings.lyricsOnNowPlaying)
            .put("autoUpdateCheck", settings.autoUpdateCheck)
            .put("lastUpdateCheckMs", settings.lastUpdateCheckMs)
            .put("latestKnownVersion", settings.latestKnownVersion)
            .put("visualizerStyle", settings.visualizerStyle.name)
            .put("customMedia", JSONArray(settings.customMedia.map { entry ->
                JSONObject()
                    .put("id", entry.id)
                    .put("uri", entry.uri)
                    .put("video", entry.isVideo)
                    .put("round", entry.round)
                    .put("spin", entry.spin)
                    .put("tracks", JSONArray(entry.trackUris))
                    .put("global", entry.global)
            }))
            .put("podcastFolders", JSONArray(settings.podcastFolders.toList()))
            .put("audiobookFolders", JSONArray(settings.audiobookFolders.toList()))
            .put("albumLayout", settings.albumLayout.name)
            .put("titleRules", writeTitleRules(settings.titleRules))
            .put("skipShortAndLong", settings.skipShortAndLong)
            .put("addedByHand", JSONArray(settings.addedByHand.toList()))
            .put("chartCountry", settings.chartCountry)
            .put("podcastChartCountry", settings.podcastChartCountry)
            .put("chartKind", settings.chartKind.name)
            .put("includePhoneLibrary", settings.includePhoneLibrary)
            .put("volumePercent", settings.volumePercent)
            .put("folders", JSONArray(settings.folders))
            .put("hiddenTabs", JSONArray(settings.hiddenTabs.toList()))
            .apply { settings.tabBar?.let { put("tabBar", JSONArray(it)) } }
            .put("replayGainEnabled", settings.replayGainEnabled)
            .put("crossfadeEnabled", settings.crossfadeEnabled)
            .put("autoDj", settings.autoDj)
            .put("crossfadeSeconds", settings.crossfadeSeconds)
            .put("eqEnabled", settings.eqEnabled)
            .put("eqBandGainsDb", JSONArray(settings.eqBandGainsDb.map { it.toDouble() }))
            .put("eqPostGainDb", settings.eqPostGainDb.toDouble())
            .apply { settings.headphoneCorrection?.let { put("headphoneCorrection", writeHeadphoneProfile(it)) } }
            .put("bassBoostDb", settings.bassBoostDb.toDouble())
            .put("loudnessEnabled", settings.loudnessEnabled)
            .put("limiterEnabled", settings.limiterEnabled)
            .put("karaokeVocalRemovalPercent", settings.karaokeVocalRemovalPercent)
            .put("karaokeKeySemitones", settings.karaokeKeySemitones)
            .put("monoAudio", settings.monoAudio)
            .put("balancePercent", settings.balancePercent)
            .put("skipSilencePodcasts", settings.skipSilencePodcasts)
            .put("skipSilenceSongs", settings.skipSilenceSongs)
            .put("bitPerfectUsb", settings.bitPerfectUsb)
            .put("deviceSoundEnabled", settings.deviceSoundEnabled)
            .put("deviceSounds", JSONArray(settings.deviceSounds.values.map { sound ->
                JSONObject()
                    .put("kind", sound.device.kind.name)
                    .put("productName", sound.device.productName)
                    .put("eqEnabled", sound.eqEnabled)
                    .put("eqBandGainsDb", JSONArray(sound.eqBandGainsDb.map { it.toDouble() }))
                    .put("eqPostGainDb", sound.eqPostGainDb.toDouble())
                    .apply { sound.headphoneCorrection?.let { put("headphoneCorrection", writeHeadphoneProfile(it)) } }
            }))
            .put("surroundPreset", settings.surroundPreset.name)
            .put("surroundAmountPercent", settings.surroundAmountPercent)
            .put("stereoWidthPercent", settings.stereoWidthPercent)
            .put("reverbPreset", settings.reverbPreset.name)
            .put("reverbMixPercent", settings.reverbMixPercent)
            .put("androidSpatialAudio", settings.androidSpatialAudio)
            .put("musixmatchKeyEncrypted", settings.musixmatchKeyEncrypted)
            .put("videoWallpaperEnabled", settings.videoWallpaperEnabled)
            .put("waveformSeekBar", settings.waveformSeekBar)
            .put("coverColours", settings.coverColours)
            .put("clearLiveWallpaper", settings.clearLiveWallpaper)
            .put("frutigerAero", settings.frutigerAero)
            .put("aquaLook", settings.aquaLook)
            .put("extraLook", settings.extraLook)
            .put("ecoLook", settings.ecoLook)
            .put("bubblesPopped", settings.bubblesPopped)
            .put("goldenBubbles", settings.goldenBubbles)
            .put("rareFinds", settings.rareFinds)
            .put("rareGirlEnabled", settings.rareGirlEnabled)
            .put("beatBestScore", settings.beatBestScore)
            .put("beatBestCombo", settings.beatBestCombo)
            .put("beatBestRank", settings.beatBestRank)
            .put("beatShowHud", settings.beatShowHud)
            .put("beatShowJudgement", settings.beatShowJudgement)
            .put("beatResultCard", settings.beatResultCard)
            .put("beatApproach", settings.beatApproach)
            .put("beatDifficulty", settings.beatDifficulty)
            .put("beatSyncMs", settings.beatSyncMs)
            .put("beatBubbleDelayMs", settings.beatBubbleDelayMs)
            .put("beatTuneFocus", settings.beatTuneFocus)
            .put("beatDensity", settings.beatDensity)
            .put("bubbleLook", settings.bubbleLook)
            .put("animeMascot", settings.animeMascot)
            .put("onboardingComplete", settings.onboardingComplete)
            .put("mascotFavorite", settings.mascotFavorite)
            .put("onboardingVersion", settings.onboardingVersion)
            .put("mascotAutoRotate", settings.mascotAutoRotate)
            .put("mascotMotion", settings.mascotMotion)
            .put("mascotReactions", settings.mascotReactions)
            .put("lookupApple", settings.lookupApple)
            .put("lookupDeezer", settings.lookupDeezer)
            .put("lookupMusicBrainz", settings.lookupMusicBrainz)
            .put("lookupAudioDb", settings.lookupAudioDb)
            .put("homeBeatCardOptIn", settings.homeBeatCard)
            .put("homeBrowseChips", settings.homeBrowseChips)
            .put("cleanScreenButton", settings.cleanScreenButton)
            .put("cleanLyrics", settings.cleanLyrics)
            .put("uiSounds", settings.uiSounds)
            .put("uiSoundsMuteWhilePlaying", settings.uiSoundsMuteWhilePlaying)
            .put("skyTint", settings.skyTint)
            .put("slowedReverb", settings.slowedReverb)
            .put("colourfulBackground", settings.colourfulBackground)
            .put("mirrorLayout", settings.mirrorLayout)
            .put("neoLight", settings.neoLight)
            .put("neoLightPercent", settings.neoLightPercent)
            .put("rayQuality", settings.rayQuality)
            .put("rowSize", settings.rowSize)
            .put("showTrackNumbers", settings.showTrackNumbers)
            .put("stripTrackNumbers", settings.stripTrackNumbers)
            .put("keepScreenOn", settings.keepScreenOn)
            .put("videoWallpaperOpacityPercent", settings.videoWallpaperOpacityPercent)
            .put("pictureSizePercent", settings.videoWallpaperSizePercent)
            .apply { settings.nowPlayingExtras?.let { put("nowPlayingExtras", JSONArray(it)) } }
            .put("globalWallpaperUri", settings.globalWallpaperUri)
            .put("hiddenFolders", JSONArray(settings.hiddenFolders.toList()))
            .put("wallpapers", JSONArray(settings.wallpapers.map { entry ->
                JSONObject()
                    .put("id", entry.id)
                    .put("videoUri", entry.videoUri)
                    .put("tracks", JSONArray(entry.trackUris))
            }))
            .put("playlists", JSONArray(settings.playlists.map { playlist ->
                JSONObject()
                    .put("id", playlist.id)
                    .put("name", playlist.name)
                    .put("tracks", JSONArray(playlist.trackUris))
                    .put("coverFile", playlist.coverFile.orEmpty())
            }))
            .put("smartPlaylists", JSONArray(settings.smartPlaylists.map(::writeSmartPlaylist)))
        try {
            if (!writeAtomically(file, root.toString())) {
                Log.w(TAG, "Couldn't replace $FILE_NAME")
            }
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't save $FILE_NAME", e)
        }
    }

    private companion object {
        const val TAG = "AppStore"
        const val FILE_NAME = "audioforge.json"
        /** How long changes must pause before they're written. */
        const val SAVE_DELAY_MS = 500L
    }
}

private fun readSmartPlaylist(obj: JSONObject) = SmartPlaylist(
    id = obj.getString("id"),
    name = obj.optString("name"),
    rules = obj.optJSONArray("rules").toObjects().map { rule ->
        SmartRule(
            field = SmartField.entries.firstOrNull { it.name == rule.optString("field") } ?: SmartField.Genre,
            op = SmartOperator.entries.firstOrNull { it.name == rule.optString("op") } ?: SmartOperator.Contains,
            value = rule.optString("value"),
        )
    },
    matchAll = obj.optBoolean("matchAll", true),
    limit = if (obj.has("limit")) obj.optInt("limit").takeIf { it > 0 } else null,
    sort = SmartSort.entries.firstOrNull { it.name == obj.optString("sort") } ?: SmartSort.Title,
)

private fun writeSmartPlaylist(playlist: SmartPlaylist): JSONObject = JSONObject()
    .put("id", playlist.id)
    .put("name", playlist.name)
    .put("matchAll", playlist.matchAll)
    .put("limit", playlist.limit ?: 0)
    .put("sort", playlist.sort.name)
    .put("rules", JSONArray(playlist.rules.map { rule ->
        JSONObject().put("field", rule.field.name).put("op", rule.op.name).put("value", rule.value)
    }))

/** Older rule versions read the same way; unknown fields are ignored, so nothing the user chose is lost. */
private fun readTitleRules(obj: JSONObject) = TitleRules(
    enabled = obj.optBoolean("enabled", true),
    order = TitleOrder.entries.firstOrNull { it.name == obj.optString("order") } ?: TitleOrder.Automatic,
    custom = obj.optJSONArray("custom").toStringList().map(String::trim).filter(String::isNotEmpty).distinct(),
    disabled = obj.optJSONArray("disabled").toStringList().toSet(),
)

private fun writeTitleRules(rules: TitleRules): JSONObject = JSONObject()
    .put("version", TitleRules.VERSION)
    .put("enabled", rules.enabled)
    .put("order", rules.order.name)
    .put("custom", JSONArray(rules.custom))
    .put("disabled", JSONArray(rules.disabled.sorted()))

private fun JSONArray?.toStringList(): List<String> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optString(it, null) }

private fun JSONArray?.toObjects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/** Exactly [count] values, 0 dB for any missing ones. */
private fun JSONArray?.toFloatList(count: Int): List<Float> =
    List(count) { index -> this?.optDouble(index, 0.0)?.toFloat()?.takeUnless { it.isNaN() } ?: 0f }

private fun readHeadphoneProfile(obj: JSONObject): HeadphoneProfile? =
    HeadphoneProfile(
        name = obj.optString("name"),
        source = obj.optString("source"),
        kind = obj.optString("kind"),
        preampDb = obj.optDouble("preampDb", 0.0).takeIf { it.isFinite() } ?: 0.0,
        filters = decodeFilters(obj.optString("filters")),
    ).takeIf { it.name.isNotEmpty() && it.filters.isNotEmpty() }

private fun writeHeadphoneProfile(profile: HeadphoneProfile): JSONObject =
    JSONObject()
        .put("name", profile.name)
        .put("source", profile.source)
        .put("kind", profile.kind)
        .put("preampDb", profile.preampDb)
        .put("filters", encodeFilters(profile.filters))
