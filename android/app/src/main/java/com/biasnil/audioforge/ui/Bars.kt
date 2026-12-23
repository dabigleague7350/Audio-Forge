package com.biasnil.audioforge.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.biasnil.audioforge.R

/** Top bar with a back arrow, shared by every detail page. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DetailTopBar(
    title: String,
    onBack: () -> Unit,
    /** True over a cover backdrop (album pages): the bar lets the picture show through. */
    transparent: Boolean = false,
    icon: ImageVector = AppIcons.MusicNote,
    actions: @Composable () -> Unit = {},
) {
    // Title, arrow and buttons take a readable ink: the accent-coloured icon vanished on teal and blue scenery.
    val ink = readableInk()
    CenterAlignedTopAppBar(
        // Always see-through: the page's background shows through every top bar (not only over a cover).
        colors = androidx.compose.material3.TopAppBarDefaults.centerAlignedTopAppBarColors(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            scrolledContainerColor = androidx.compose.ui.graphics.Color.Transparent,
            navigationIconContentColor = ink,
            titleContentColor = ink,
            actionIconContentColor = ink,
        ),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        navigationIcon = {
            IconButton(onClick = onBack) {
                Icon(AppIcons.Back, contentDescription = stringResource(R.string.back))
            }
        },
        actions = { actions() },
    )
}

/** A ⋮ button with a dropdown; each item gets a `close` to call when tapped. */
@Composable
internal fun OverflowMenu(content: @Composable (close: () -> Unit) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(AppIcons.MoreVert, contentDescription = stringResource(R.string.more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            content { expanded = false }
        }
    }
}

/** The key of the Home pseudo-tab (the first item of the tab bar). */
const val HOME_TAB_KEY = "Home"

/** The bottom tab bar: see [AeroDock]. */
@Composable
fun AppTabBar(
    items: List<Pair<String, LibraryTab?>>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    AeroDock(items, selected, onSelect)
}
