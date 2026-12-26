package dev.sukihoshino.piliplus.miuix.ui

import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.sukihoshino.piliplus.miuix.ui.navigation.AppTab
import dev.sukihoshino.piliplus.miuix.ui.screen.HomeScreen
import dev.sukihoshino.piliplus.miuix.ui.screen.PlaceholderScreen
import dev.sukihoshino.piliplus.miuix.ui.screen.SettingsScreen
import dev.sukihoshino.piliplus.miuix.ui.theme.AppUiMode
import dev.sukihoshino.piliplus.miuix.ui.theme.PiliPlusUiTokens
import dev.sukihoshino.piliplus.miuix.ui.components.PiliPlusCard
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassMaterials
import top.yukonga.miuix.kmp.material.GlassShadows
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PiliPlusApp(
    uiMode: AppUiMode,
    onUiModeChange: (AppUiMode) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Home) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // Keep one system-back stack for both visual modes. The innermost enabled
    // handler in SettingsScreen takes precedence while a settings category is open.
    PredictiveBackHandler(
        enabled = showSettings || selectedTab != AppTab.Home,
    ) { progress ->
        progress.collect { }
        when {
            showSettings -> showSettings = false
            selectedTab != AppTab.Home -> selectedTab = AppTab.Home
        }
    }

    when (uiMode) {
        AppUiMode.Miuix -> MiuixPiliPlusShell(
            selectedTab = selectedTab,
            showSettings = showSettings,
            onSelectTab = {
                selectedTab = it
                showSettings = false
            },
            onOpenSettings = { showSettings = true },
            onUiModeChange = onUiModeChange,
        )
        AppUiMode.Material -> MaterialPiliPlusShell(
            selectedTab = selectedTab,
            showSettings = showSettings,
            onSelectTab = {
                selectedTab = it
                showSettings = false
            },
            onOpenSettings = { showSettings = true },
            onUiModeChange = onUiModeChange,
        )
    }
}

@Composable
private fun MiuixPiliPlusShell(
    selectedTab: AppTab,
    showSettings: Boolean,
    onSelectTab: (AppTab) -> Unit,
    onOpenSettings: () -> Unit,
    onUiModeChange: (AppUiMode) -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val pageTitle = if (showSettings) "设置" else selectedTab.title
    val backdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)

    val navigationItems = remember {
        listOf(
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
    }

    val isDark = isSystemInDarkTheme()
    val dockMaterial = remember(isDark) {
        // The stock floating-bar material is a 20dp pure-thin glass layer.
        // A slightly longer blur lets the background colors blend instead of
        // leaving the capsule looking like a flat translucent gray pill.
        GlassMaterials.puredThinGlass(isDark).copy(blurRadius = 30.dp)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MiuixScaffold(
            topBar = {
                GlassTopAppBar(
                    title = pageTitle,
                    largeTitle = pageTitle,
                    subtitle = "Xiaomi HyperOS 4 · 柔光玻璃",
                    scrollBehavior = scrollBehavior,
                    progressiveBlur = true,
                    backdrop = backdrop,
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    // Record the opaque page background inside the backdrop.
                    // The floating dock is rendered outside this recording layer.
                    .layerBackdrop(backdrop)
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(
                                MiuixTheme.colorScheme.surface,
                                MiuixTheme.colorScheme.primaryContainer.copy(alpha = 0.16f),
                                MiuixTheme.colorScheme.secondaryContainerVariant.copy(alpha = 0.20f),
                                MiuixTheme.colorScheme.surface,
                            ),
                        ),
                    ),
            ) {
                when {
                    showSettings -> SettingsScreen(
                        uiMode = AppUiMode.Miuix,
                        onUiModeChange = onUiModeChange,
                        modifier = Modifier.padding(innerPadding),
                    )
                    selectedTab == AppTab.Home -> HomeScreen(
                        modifier = Modifier.padding(innerPadding),
                        scrollBehavior = scrollBehavior,
                    )
                    selectedTab == AppTab.Profile -> MiuixProfileScreen(
                        modifier = Modifier.padding(innerPadding),
                        onOpenSettings = onOpenSettings,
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

        GlassNavigationBar(
            items = navigationItems,
            selectedIndex = AppTab.entries.indexOf(selectedTab),
            onSelect = { index ->
                onSelectTab(AppTab.entries.getOrElse(index) { AppTab.Home })
            },
            backdrop = backdrop,
            defaultWindowInsetsPadding = true,
            visible = true,
            style = GlassDefaults.style(isDark),
            material = dockMaterial,
            stroke = GlassNavigationBarDefaults.stroke(),
            shadow = GlassShadows.Float,
            height = 66.dp,
            alpha = 1f,
            indicatorColor = MiuixTheme.colorScheme.primaryContainer.copy(
                alpha = if (isDark) 0.34f else 0.24f,
            ),
            indicatorPressedColor = MiuixTheme.colorScheme.primary.copy(
                alpha = if (isDark) 0.38f else 0.24f,
            ),
            selectedColor = MiuixTheme.colorScheme.primary,
            unselectedColor = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 22.dp),
        )
    }
}

@Composable
private fun MiuixProfileScreen(
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            MiuixText("我的", color = MiuixTheme.colorScheme.onBackground)
            MiuixText(
                "账户、收藏、历史与应用设置的原生迁移入口。",
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            )
        }
        item {
            PiliPlusCard(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenSettings),
                contentPadding = 16.dp,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MiuixIcon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.size(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        MiuixText("设置", color = MiuixTheme.colorScheme.onSurface)
                        MiuixText(
                            "推荐流、播放器、弹幕、评论、动态与外观设置",
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        )
                    }
                    MiuixIcon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
        }
    }
}

private data class MaterialNavItem(
    val tab: AppTab,
    val icon: ImageVector,
)

@Composable
private fun MaterialPiliPlusShell(
    selectedTab: AppTab,
    showSettings: Boolean,
    onSelectTab: (AppTab) -> Unit,
    onOpenSettings: () -> Unit,
    onUiModeChange: (AppUiMode) -> Unit,
) {
    val navItems = remember {
        listOf(
            MaterialNavItem(AppTab.Home, Icons.Rounded.Home),
            MaterialNavItem(AppTab.Dynamic, Icons.Rounded.PlayArrow),
            MaterialNavItem(AppTab.Following, Icons.Rounded.FavoriteBorder),
            MaterialNavItem(AppTab.Profile, Icons.Rounded.Person),
        )
    }
    val pageTitle = if (showSettings) "设置" else selectedTab.title

    Scaffold(
        topBar = {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(pageTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Android 17 · Material 3 Expressive",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar {
                navItems.forEach { item ->
                    NavigationBarItem(
                        selected = selectedTab == item.tab,
                        onClick = { onSelectTab(item.tab) },
                        icon = { androidx.compose.material3.Icon(item.icon, contentDescription = item.tab.label) },
                        label = { Text(item.tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        when {
            showSettings -> SettingsScreen(
                uiMode = AppUiMode.Material,
                onUiModeChange = onUiModeChange,
                modifier = Modifier.padding(innerPadding),
            )
            selectedTab == AppTab.Home -> MaterialHomeScreen(Modifier.padding(innerPadding))
            selectedTab == AppTab.Profile -> MaterialProfileScreen(
                modifier = Modifier.padding(innerPadding),
                onOpenSettings = onOpenSettings,
            )
            else -> MaterialPlaceholderScreen(
                title = selectedTab.title,
                description = selectedTab.description,
                modifier = Modifier.padding(innerPadding),
            )
        }
    }
}

@Composable
private fun MaterialHomeScreen(modifier: Modifier = Modifier) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            ) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("PiliPlus", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("原生体验，从这里开始。", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    Text("Flutter 版本继续保留，原生界面会在独立模块中逐步重建。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
        item {
            Text("内容入口", style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MaterialHomeShortcut("视频", Modifier.weight(1f))
                MaterialHomeShortcut("番剧", Modifier.weight(1f))
                MaterialHomeShortcut("我的", Modifier.weight(1f))
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("继续观看", style = MaterialTheme.typography.titleMedium)
                    Text("播放器和播放记录接入后，会在这里恢复进度。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("迁移模块", style = MaterialTheme.typography.titleMedium)
                    Text("视频与播放器、搜索与发现、动态与关注、账户与个人中心", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MaterialHomeShortcut(title: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier.height(92.dp)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(title, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun MaterialProfileScreen(
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("我的", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text("账户、收藏、历史与应用设置的原生迁移入口。", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenSettings),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.Icon(Icons.Rounded.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("设置", style = MaterialTheme.typography.titleMedium)
                        Text("推荐流、播放器、弹幕、评论、动态与外观设置", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    androidx.compose.material3.Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MaterialPlaceholderScreen(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(description, modifier = Modifier.padding(18.dp), style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            "该页面将在后续功能迁移阶段接入真实数据与交互。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
