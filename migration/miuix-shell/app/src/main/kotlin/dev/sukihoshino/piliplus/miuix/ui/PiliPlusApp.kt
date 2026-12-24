package dev.sukihoshino.piliplus.miuix.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import dev.sukihoshino.piliplus.miuix.ui.navigation.AppTab
import dev.sukihoshino.piliplus.miuix.ui.screen.HomeScreen
import dev.sukihoshino.piliplus.miuix.ui.screen.PlaceholderScreen
import dev.sukihoshino.piliplus.miuix.ui.theme.PiliPlusUiTokens
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar

@Composable
fun PiliPlusApp() {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Home) }
    val scrollBehavior = MiuixScrollBehavior()

    val navigationItems = listOf(
        GlassNavigationItem(
            icon = Icons.Rounded.Home,
            label = AppTab.Home.label,
            contentDescription = AppTab.Home.label,
        ),
        GlassNavigationItem(
            icon = Icons.Rounded.PlayArrow,
            label = AppTab.Dynamic.label,
            contentDescription = AppTab.Dynamic.label,
        ),
        GlassNavigationItem(
            icon = Icons.Rounded.FavoriteBorder,
            label = AppTab.Following.label,
            contentDescription = AppTab.Following.label,
        ),
        GlassNavigationItem(
            icon = Icons.Rounded.Person,
            label = AppTab.Profile.label,
            contentDescription = AppTab.Profile.label,
        ),
    )

    Scaffold(
        topBar = {
            GlassTopAppBar(
                title = selectedTab.title,
                largeTitle = selectedTab.title,
                subtitle = "PiliPlus · Miuix 原生迁移版",
                scrollBehavior = scrollBehavior,
                progressiveBlur = false,
                backdrop = null,
            )
        },
        bottomBar = {
            GlassNavigationBar(
                items = navigationItems,
                selectedIndex = AppTab.entries.indexOf(selectedTab),
                onSelect = { index ->
                    selectedTab = AppTab.entries.getOrElse(index) { AppTab.Home }
                },
                backdrop = null,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PiliPlusUiTokens.DockHorizontalPadding),
            )
        },
    ) { innerPadding ->
        when (selectedTab) {
            AppTab.Home -> HomeScreen(
                modifier = Modifier.padding(innerPadding),
                scrollBehavior = scrollBehavior,
            )
            else -> PlaceholderScreen(
                title = selectedTab.title,
                description = selectedTab.description,
                modifier = Modifier.padding(innerPadding),
                scrollBehavior = scrollBehavior,
            )
        }
    }
}
