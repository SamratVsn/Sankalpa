package com.samratvsn.sankalpa.ui.shell

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.samratvsn.sankalpa.R
import com.samratvsn.sankalpa.ui.cards.CardsScreen
import com.samratvsn.sankalpa.ui.now.NowScreen
import com.samratvsn.sankalpa.ui.progress.ProgressScreen
import com.samratvsn.sankalpa.ui.settings.SettingsScreen

enum class SankalpaTab(val labelRes: Int, val icon: ImageVector) {
    NOW(R.string.tab_now, Icons.Filled.Home),
    CARDS(R.string.tab_cards, Icons.AutoMirrored.Filled.List),
    PROGRESS(R.string.tab_progress, Icons.Filled.DateRange),
    SETTINGS(R.string.tab_settings, Icons.Filled.Settings),
}

@Composable
fun SankalpaApp() {
    var selectedTab by rememberSaveable { mutableStateOf(SankalpaTab.NOW) }
    var cardsEditorOpen by rememberSaveable { mutableStateOf(false) }
    val editorFullScreen = selectedTab == SankalpaTab.CARDS && cardsEditorOpen

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = if (editorFullScreen) WindowInsets(0, 0, 0, 0) else ScaffoldDefaults.contentWindowInsets,
        bottomBar = {
            if (!editorFullScreen) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    SankalpaTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            icon = { Icon(tab.icon, contentDescription = stringResource(tab.labelRes)) },
                            label = { Text(stringResource(tab.labelRes)) },
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            when (selectedTab) {
                SankalpaTab.NOW -> NowScreen()
                SankalpaTab.CARDS -> CardsScreen(
                    onEditorActiveChanged = { cardsEditorOpen = it },
                )
                SankalpaTab.PROGRESS -> ProgressScreen()
                SankalpaTab.SETTINGS -> SettingsScreen()
            }
        }
    }
}
