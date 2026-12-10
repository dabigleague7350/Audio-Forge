
# Audio Forge patch updater.
# Run from the project root (the directory containing android/):
#     python3 apply_updates.py
from pathlib import Path

ROOT = Path(__file__).resolve().parent
JAVA = ROOT / "android/app/src/main/java/com/biasnil/audioforge"

def read(rel):
    p = JAVA / rel
    if not p.exists():
        raise SystemExit(f"Missing source file: {p}")
    return p, p.read_text(encoding="utf-8")

def rep(s, old, new, label):
    n = s.count(old)
    if n != 1:
        raise SystemExit(f"{label}: expected one source match, found {n}. Check your source revision.")
    return s.replace(old, new, 1)

# AudioForgeApp: page and sheet transitions
p, s = read("ui/AudioForgeApp.kt")
base = 'internal val SOFT_LANDING = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)'
if "private const val PAGE_MS" not in s:
    s = rep(s, base, base + '''

/** Page slide/fade length (ms). Short enough to feel instant, long enough to read as motion. */
private const val PAGE_MS = 300
private const val PAGE_FADE_MS = 200
/** Now Playing growing out of / shrinking into the mini player. */
private const val SHEET_MS = 380''', "AudioForgeApp constants")
if "sheet && opening ->" in s:
    start = s.index("                            sheet && opening ->")
    end = s.index("                            else -> // one page replaced by another", start)
    new = '''                            sheet && opening ->
                                (scaleIn(tween<Float>(SHEET_MS, easing = SOFT_LANDING), initialScale = 0.12f, transformOrigin = miniPlayerOrigin) +
                                    fadeIn(tween<Float>(PAGE_FADE_MS, easing = LinearOutSlowInEasing))) togetherWith ExitTransition.None
                            sheet ->
                                (fadeIn(tween<Float>(PAGE_FADE_MS / 2)) togetherWith
                                    (scaleOut(tween<Float>(SHEET_MS - 40, easing = SOFT_LANDING), targetScale = 0.12f, transformOrigin = miniPlayerOrigin) +
                                        fadeOut(tween<Float>(PAGE_FADE_MS, delayMillis = 60, easing = LinearOutSlowInEasing))))
                                    .apply { targetContentZIndex = -1f }
                            opening ->
                                // Slide + fade only: a scale on a full-screen page forces an extra offscreen layer every frame.
                                (slideInHorizontally(tween<IntOffset>(PAGE_MS, easing = SOFT_LANDING)) { it / 5 } +
                                    fadeIn(tween<Float>(PAGE_FADE_MS, easing = LinearOutSlowInEasing))) togetherWith
                                    (slideOutHorizontally(tween<IntOffset>(PAGE_MS, easing = SOFT_LANDING)) { -it / 10 } +
                                        fadeOut(tween<Float>(PAGE_FADE_MS - 60, easing = LinearOutSlowInEasing)))
                            closing ->
                                ((slideInHorizontally(tween<IntOffset>(PAGE_MS, easing = SOFT_LANDING)) { -it / 10 } +
                                    fadeIn(tween<Float>(PAGE_FADE_MS, easing = LinearOutSlowInEasing))) togetherWith
                                    (slideOutHorizontally(tween<IntOffset>(PAGE_MS - 40, easing = SOFT_LANDING)) { it / 5 } +
                                        fadeOut(tween<Float>(PAGE_FADE_MS, easing = LinearOutSlowInEasing))))
                                    .apply { targetContentZIndex = -1f }
'''
    s = s[:start] + new + s[end:]
elif "private const val PAGE_MS" not in s:
    raise SystemExit("AudioForgeApp transition block not found")
s = s.replace("fadeIn(tween<Float>(260, delayMillis = 100)) togetherWith fadeOut(tween<Float>(100))",
              "fadeIn(tween<Float>(180, delayMillis = 60)) togetherWith fadeOut(tween<Float>(80))")
s = s.replace('animationSpec = tween(durationMillis = 400, easing = SOFT_LANDING),\n                    label = "pagesDim"',
              'animationSpec = tween(durationMillis = PAGE_MS, easing = SOFT_LANDING),\n                    label = "pagesDim"')

# HomeScreen
p2, h = read("ui/HomeScreen.kt")
if "onSearch: () -> Unit" not in h:
    h = rep(h, '''    onShuffleAll: () -> Unit,
    onRequestAudioPermission: () -> Unit,
) {
    val container = LocalAppContainer.current
    val tracks by container.library.tracks''', '''    onShuffleAll: () -> Unit,
    onRequestAudioPermission: () -> Unit,
    onSearch: () -> Unit,
) {
    val container = LocalAppContainer.current
    val tracks by container.library.tracks''', "HomeScreen callback")
if "val seed = remember { System.nanoTime() }" not in h:
    h = rep(h, '''    // Changes only when the shuffle button is tapped, so the random lists stay put while you scroll.
    var seed by rememberSaveable { mutableStateOf(System.nanoTime()) }''', '''    // Fresh every time Home is entered (the screen leaves composition when you switch tabs), so the
    // suggestions refresh by themselves; it stays put while you scroll. The library itself is rescanned
    // from LibraryScreen when Home is entered.
    val seed = remember { System.nanoTime() }''', "HomeScreen seed")
if "IconButton(onClick = onSearch)" not in h:
    h = rep(h, '''            IconButton(onClick = { seed = System.nanoTime() }) {
                Icon(AppIcons.Refresh, contentDescription = "Refresh suggestions")
            }
            IconButton(onClick = { onOpen(LibraryTab.Songs) }) {
                Icon(AppIcons.Search, contentDescription = stringResource(LibraryTab.Songs.title))
            }''', '''            IconButton(onClick = onSearch) {
                Icon(AppIcons.Search, contentDescription = stringResource(R.string.search_hint))
            }''', "HomeScreen search button")

# Bars
p3, b = read("ui/Bars.kt")
if 'label = "tabWeight"' not in b:
    b = rep(b, '''                val isSelected = key == selected
                val color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface''', '''                val isSelected = key == selected
                val animatedWeight by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (isSelected) 2.4f else 1f,
                    animationSpec = androidx.compose.animation.core.tween(240, easing = SOFT_LANDING),
                    label = "tabWeight",
                )
                val pill by androidx.compose.animation.animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    else androidx.compose.ui.graphics.Color.Transparent,
                    animationSpec = androidx.compose.animation.core.tween(240),
                    label = "tabPill",
                )
                val color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface''', "Bars animation")
    b = rep(b, '''                        .weight(if (isSelected) 2.4f else 1f)
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                            else androidx.compose.ui.graphics.Color.Transparent
                        )''', '''                        .weight(animatedWeight)
                        .clip(RoundedCornerShape(50))
                        .drawBehind { drawRect(pill) }''', "Bars pill")
if "import androidx.compose.ui.draw.drawBehind" not in b:
    b = rep(b, "import androidx.compose.ui.draw.clip", "import androidx.compose.ui.draw.clip\nimport androidx.compose.ui.draw.drawBehind", "Bars drawBehind import")
if "import androidx.compose.runtime.getValue" not in b:
    b = rep(b, "import androidx.compose.runtime.Composable", "import androidx.compose.runtime.Composable\nimport androidx.compose.runtime.getValue", "Bars getValue import")

# MiniPlayerBar
p4, m = read("ui/MiniPlayerBar.kt")
if "val positionState = rememberPlaybackPositionMs()" not in m:
    m = rep(m, "val position by rememberPlaybackPositionMs()", "val positionState = rememberPlaybackPositionMs()", "MiniPlayerBar state")
if "positionState.value.toFloat()" not in m:
    start = m.index("            val fraction = if (state.durationMs")
    end = m.index("        }\n    }\n}\n", start)
    block = '''            val durationMs = state.durationMs
            val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            val fillColor = MaterialTheme.colorScheme.primary
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 30.dp, end = 30.dp, bottom = 6.dp)
                    .fillMaxWidth()
                    .height(3.dp)
                    // The position is read only while drawing: a tick redraws this line, not the whole bar.
                    .drawBehind {
                        val radius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f)
                        drawRoundRect(trackColor, cornerRadius = radius)
                        val fraction = if (durationMs > 0) (positionState.value.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
                        if (fraction > 0f) drawRoundRect(fillColor, size = androidx.compose.ui.geometry.Size(size.width * fraction, size.height), cornerRadius = radius)
                    },
            )
'''
    m = m[:start] + block + m[end:]
if "import androidx.compose.ui.draw.drawBehind" not in m:
    m = rep(m, "import androidx.compose.ui.draw.clip", "import androidx.compose.ui.draw.clip\nimport androidx.compose.ui.draw.drawBehind", "MiniPlayerBar drawBehind import")

# CoverBackdrop
p5, c = read("ui/CoverBackdrop.kt")
if "val melt = Brush.verticalGradient" not in c:
    start = c.index("                // Keeps text readable")
    end = c.index("            }\n        }\n    }\n}", start)
    overlay = '''                // Keeps text readable (dark glass / milky glass), then melts into the page colour
                // at the bottom where lists and the player sit: one overlay pass, not two layers.
                val veil = (if (dark) Color.Black else Color.White).copy(alpha = if (dark) 0.38f else 0.42f)
                val melt = Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.55f to page.copy(alpha = 0.30f),
                    1f to page.copy(alpha = 0.92f),
                )
                Box(Modifier.fillMaxSize().drawBehind { drawRect(veil); drawRect(melt) })
'''
    c = c[:start] + overlay + c[end:]
c = c.replace("tween(700)", "tween(450)")
if "import androidx.compose.ui.draw.drawBehind" not in c:
    c = rep(c, "import androidx.compose.ui.draw.alpha", "import androidx.compose.ui.draw.alpha\nimport androidx.compose.ui.draw.drawBehind", "CoverBackdrop drawBehind import")

# LibraryRepository
p6, r = read("data/LibraryRepository.kt")
if "fun refreshIfStale" not in r:
    r = rep(r, '''    /** Full rescan: picks up new files and drops ones that are gone. */
    fun refresh() {''', '''    /** When the last scan finished (SystemClock.elapsedRealtime), 0 = none yet. */
    @Volatile
    private var lastScanFinishedAt = 0L

    /**
     * A rescan for when the person comes back to a screen (Home, Settings): skipped while one is
     * already running or if the last one was recent, so moving between tabs never piles up scans.
     */
    fun refreshIfStale(minAgeMs: Long = 30_000L) {
        if (_scanning.value) return
        val last = lastScanFinishedAt
        if (last != 0L && SystemClock.elapsedRealtime() - last < minAgeMs) return
        refresh()
    }

    /** Full rescan: picks up new files and drops ones that are gone. */
    fun refresh() {''', "LibraryRepository refreshIfStale")
    r = rep(r, '''                publish()
                Log.i(TAG, "Library scan:''', '''                publish()
                lastScanFinishedAt = SystemClock.elapsedRealtime()
                Log.i(TAG, "Library scan:''', "LibraryRepository timestamp")
if "import android.os.SystemClock" not in r:
    # Keep the Kotlin package declaration as the first source line.
    lines = r.splitlines(keepends=True)
    package_index = next((i for i, line in enumerate(lines) if line.startswith("package ")), None)
    if package_index is None:
        raise SystemExit("LibraryRepository.kt has no package declaration")
    lines.insert(package_index + 1, "import android.os.SystemClock\n")
    r = "".join(lines)

# TracksTab
p7, t = read("ui/TracksTab.kt")
if "var searchPending by mutableStateOf(false)" not in t:
    t = rep(t, '''    var selection by mutableStateOf(emptySet<String>())

    fun endSelecting() {''', '''    var selection by mutableStateOf(emptySet<String>())
    /** Set by Home's search button: the Songs tab opens its search box with the keyboard up, then clears it. */
    var searchPending by mutableStateOf(false)

    fun endSelecting() {''', "TracksTab pending search")
if "var focusTick by remember" not in t:
    t = rep(t, '''        var searchOpen by rememberSaveable { mutableStateOf(false) }
        if (searchOpen || state.query.isNotEmpty()) {
            SongsSearchField(
                state = state,''', '''        var searchOpen by rememberSaveable { mutableStateOf(false) }
        var focusTick by remember { mutableStateOf(0) }
        LaunchedEffect(state.searchPending) {
            if (state.searchPending) {
                searchOpen = true
                focusTick++
                state.searchPending = false
            }
        }
        if (searchOpen || state.query.isNotEmpty()) {
            SongsSearchField(
                state = state,
                focusTick = focusTick,''', "TracksTab focus tick")
if "focusTick++" not in t:
    t = rep(t, '''                IconButton(onClick = { searchOpen = true }) {''', '''                IconButton(onClick = {
                    searchOpen = true
                    focusTick++
                }) {''', "TracksTab search icon")
if "focusTick: Int" not in t:
    t = rep(t, '''private fun SongsSearchField(state: SongsTabState, modifier: Modifier = Modifier) {
    SearchField(query = state.query, onQueryChange = { state.query = it }, modifier = modifier)''', '''private fun SongsSearchField(state: SongsTabState, focusTick: Int, modifier: Modifier = Modifier) {
    SearchField(query = state.query, onQueryChange = { state.query = it }, modifier = modifier, focusTick = focusTick)''', "TracksTab search field")
if "val focusRequester = remember" not in t:
    t = rep(t, '''fun SearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {''', '''fun SearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier, focusTick: Int = 0) {
    // Each time focusTick goes up the box takes focus (and so shows the keyboard).
    val focusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    LaunchedEffect(focusTick) {
        if (focusTick > 0) {
            try {
                focusRequester.requestFocus()
            } catch (e: IllegalStateException) {
                // Not attached yet: the person can still tap the box.
            }
        }
    }''', "TracksTab FocusRequester")
if "modifier = modifier.focusRequester(focusRequester)" not in t:
    t = rep(t, '''        modifier = modifier,
    )
}

/** The sort button in the Songs title bar''', '''        modifier = modifier.focusRequester(focusRequester),
    )
}

/** The sort button in the Songs title bar''', "TracksTab focus modifier")
if "import androidx.compose.ui.focus.focusRequester" not in t:
    t = rep(t, "import androidx.compose.ui.graphics.Color", "import androidx.compose.ui.focus.focusRequester\nimport androidx.compose.ui.graphics.Color", "TracksTab focus import")

# AudioForgeApp: auto-rescan and Home -> Songs search
if "container.library.refreshIfStale()" not in s:
    s = rep(s, '''    BackHandler(enabled = selectedKey == MORE_KEY && moreTab != null) { moreTabName = null }
''', '''    BackHandler(enabled = selectedKey == MORE_KEY && moreTab != null) { moreTabName = null }

    // Home and Settings look at the library, so entering either one rescans it (skipped when a scan
    // just ran or is running) -- no refresh button needed.
    val onSettingsScreen = selectedKey == LibraryTab.Settings.name || (selectedKey == MORE_KEY && moreTab == LibraryTab.Settings)
    LaunchedEffect(selectedKey == HOME_TAB_KEY, onSettingsScreen) {
        if (selectedKey == HOME_TAB_KEY || onSettingsScreen) container.library.refreshIfStale()
    }
''', "AudioForgeApp automatic refresh")
if "onSearch = {" not in s:
    s = rep(s, '''                    onShuffleAll = { container.playback.playShuffled(tracks, from = null) },
                    onRequestAudioPermission = onRequestAudioPermission,
                )''', '''                    onShuffleAll = { container.playback.playShuffled(tracks, from = null) },
                    onRequestAudioPermission = onRequestAudioPermission,
                    onSearch = {
                        // Open Songs with its search box focused, not just the Songs list.
                        songsState.searchPending = true
                        if (LibraryTab.Songs in barTabs) {
                            selectedKey = LibraryTab.Songs.name
                        } else {
                            moreTabName = LibraryTab.Songs.name
                            selectedKey = MORE_KEY
                        }
                    },
                )''', "AudioForgeApp Home search callback")

# Write all changed files only after transformations have passed.
for path, content in [(p,s),(p2,h),(p3,b),(p4,m),(p5,c),(p6,r),(p7,t)]:
    path.write_text(content, encoding="utf-8")
    print("Updated", path.relative_to(ROOT))
print("All requested updates applied.")
