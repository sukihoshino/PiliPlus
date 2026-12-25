package dev.sukihoshino.piliplus.miuix.ui

import androidx.compose.foundation.layout.Box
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
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PiliPlusApp() {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Home) }
    val scrollBehavior = MiuixScrollBehavior()

    // Capture the page once and let both glass bars sample the same live backdrop.
    val backdrop = rememberLayerBackdrop(
        backgroundColor = MiuixTheme.colorScheme.surface,
    )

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
                progressiveBlur = true,
                backdrop = backdrop,
            )
        },
        bottomBar = {
            GlassNavigationBar(
                items = navigationItems,
                selectedIndex = AppTab.entries.indexOf(selectedTab),
                onSelect = { index ->
                    selectedTab = AppTab.entries.getOrElse(index) { AppTab.Home }
                },
                backdrop = backdrop,
                // Miuix owns the floating bottom inset and navigation-bar safe area.
                defaultWindowInsetsPadding = true,
                visible = true,
                shadow = GlassShadows.Float,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PiliPlusUiTokens.DockHorizontalPadding),
            )
        },
    ) { innerPadding ->
        Box(modifier = Modifier.layerBackdrop(backdrop)) {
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
}
