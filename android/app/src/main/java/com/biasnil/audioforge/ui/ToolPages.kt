package com.biasnil.audioforge.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.biasnil.audioforge.R

/*
 * Library tools as pages of their own, so a press and hold on Now Playing goes straight to the tool itself
 * (not to its settings) and Back returns to the song.
 */

@Composable
fun WallpapersPage(onBack: () -> Unit, onOpenPage: (Page) -> Unit) =
    ToolPage(stringResource(R.string.tab_wallpapers), onBack) { WallpapersTab(onOpenPage) }

@Composable
fun EffectsPage(onBack: () -> Unit, onOpenPage: (Page) -> Unit) =
    ToolPage(stringResource(R.string.effects), onBack) { EffectsTab(onOpenPage) }

@Composable
fun VisualizersPage(onBack: () -> Unit, onOpenPage: (Page) -> Unit) =
    ToolPage(stringResource(R.string.visualizer), onBack) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = 24.dp)) {
            VisualizerSettings(onOpenPage)
        }
    }

@Composable
private fun ToolPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Scaffold(topBar = { DetailTopBar(title, onBack) }) { innerPadding ->
        Box(Modifier.padding(innerPadding).fillMaxSize()) { content() }
    }
}
