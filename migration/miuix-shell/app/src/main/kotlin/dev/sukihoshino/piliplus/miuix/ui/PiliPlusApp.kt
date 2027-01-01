package dev.sukihoshino.piliplus.miuix.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import dev.sukihoshino.piliplus.miuix.ui.navigation.AppTab
import dev.sukihoshino.piliplus.miuix.ui.screen.HomeScreen
import dev.sukihoshino.piliplus.miuix.ui.screen.MineScreen
import dev.sukihoshino.piliplus.miuix.ui.screen.PlaceholderScreen
import dev.sukihoshino.piliplus.miuix.ui.screen.SettingsScreen
import dev.sukihoshino.piliplus.miuix.ui.theme.AppUiMode
import dev.sukihoshino.piliplus.miuix.ui.theme.PiliPlusUiTokens
import dev.sukihoshino.piliplus.miuix.ui.components.PiliPlusCard
import dev.sukihoshino.piliplus.miuix.ui.components.LiquidGlassDock
import dev.sukihoshino.piliplus.miuix.ui.components.LiquidGlassDockItem
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun PiliPlusApp(
    uiMode: AppUiMode,
    onUiModeChange: (AppUiMode) -> Unit,
) {
    var selectedTab by rememberSaveable { mutableStateOf(AppTab.Home) }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var settingsOverlayVisible by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showSettings) {
        if (!showSettings) settingsOverlayVisible = false
    }
    val handleBack = {
        when {
            showSettings -> showSettings = false
            selectedTab != AppTab.Home -> selectedTab = AppTab.Home
        }
    }

    when (uiMode) {
        AppUiMode.Miuix -> MiuixPiliPlusShell(
            selectedTab = selectedTab,
            showSettings = showSettings,
            settingsOverlayVisible = settingsOverlayVisible,
            onSettingsOverlayVisibilityChange = { settingsOverlayVisible = it },
            onSelectTab = {
                selectedTab = it
                showSettings = false
            },
            onOpenSettings = { showSettings = true },
            onBack = handleBack,
            onUiModeChange = onUiModeChange,
        )
        AppUiMode.Material -> MaterialPiliPlusShell(
            selectedTab = selectedTab,
            showSettings = showSettings,
            settingsOverlayVisible = settingsOverlayVisible,
            onSettingsOverlayVisibilityChange = { settingsOverlayVisible = it },
            onSelectTab = {
                selectedTab = it
                showSettings = false
            },
            onOpenSettings = { showSettings = true },
            onBack = handleBack,
            onUiModeChange = onUiModeChange,
        )
    }
}

@Composable
private fun MiuixPiliPlusShell(
    selectedTab: AppTab,
    showSettings: Boolean,
    settingsOverlayVisible: Boolean,
    onSettingsOverlayVisibilityChange: (Boolean) -> Unit,
    onSelectTab: (AppTab) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    onUiModeChange: (AppUiMode) -> Unit,
) {
    var settingsDetailOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showSettings) {
        if (!showSettings) settingsDetailOpen = false
    }
    val backEnabled = if (showSettings) !settingsDetailOpen else selectedTab != AppTab.Home
    val backProgress = remember { Animatable(0f) }
    var backGestureActive by remember { mutableStateOf(false) }
    var backSwipeDirection by remember { mutableFloatStateOf(1f) }

    PredictiveBackHandler(enabled = backEnabled) { events ->
        backGestureActive = true
        try {
            events.collect { event ->
                backSwipeDirection = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                backProgress.snapTo(event.progress)
            }
            backProgress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 900f))
            // Remove the outgoing shell before switching navigation state. Keeping both
            // layers alive for one more frame can briefly draw the destination twice.
            backGestureActive = false
            onBack()
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                backProgress.animateTo(
                    0f,
                    spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium),
                )
            }
            throw cancelled
        } finally {
            backGestureActive = false
            backProgress.snapTo(0f)
        }
    }

    val backTargetTab = if (showSettings) selectedTab else AppTab.Home
    val dockSelectedTab = if (backGestureActive && backProgress.value > 0.5f) backTargetTab else selectedTab

    // Paint the complete shell viewport before either page is transformed.
    // Predictive-back clipping can expose pixels outside both layers; this underlay
    // prevents Android's default white window background from showing as a top strip.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface),
    ) {
        val progress = if (backGestureActive) backProgress.value.coerceIn(0f, 1f) else 0f
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }

        if (backGestureActive) {
            MiuixShellLayer(
                selectedTab = backTargetTab,
                showSettings = false,
                dockSelectedTab = backTargetTab,
                onSelectTab = onSelectTab,
                onOpenSettings = onOpenSettings,
                onSettingsDetailChanged = {},
                settingsOverlayVisible = false,
                onSettingsOverlayVisibilityChange = {},
                showDock = false,
                onUiModeChange = onUiModeChange,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = -backSwipeDirection * widthPx * 0.25f * (1f - progress)
                        scaleX = 0.985f + 0.015f * progress
                        scaleY = 0.985f + 0.015f * progress
                        shape = RoundedCornerShape(24.dp * (1f - progress))
                        clip = progress < 1f
                        alpha = 0.92f + 0.08f * progress
                    },
            )
        }

        MiuixShellLayer(
            selectedTab = selectedTab,
            showSettings = showSettings,
            dockSelectedTab = dockSelectedTab,
            onSelectTab = onSelectTab,
            onOpenSettings = onOpenSettings,
            onSettingsDetailChanged = { settingsDetailOpen = it },
            settingsOverlayVisible = settingsOverlayVisible,
            onSettingsOverlayVisibilityChange = onSettingsOverlayVisibilityChange,
            onUiModeChange = onUiModeChange,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = backSwipeDirection * widthPx * progress
                    scaleX = 1f - 0.012f * progress
                    scaleY = 1f - 0.012f * progress
                    shape = RoundedCornerShape(28.dp * progress)
                    clip = progress > 0f
                    alpha = 1f
                    shadowElevation = 18.dp.toPx() * (1f - progress)
                },
        )
    }
}

@Composable
private fun MiuixShellLayer(
    selectedTab: AppTab,
    showSettings: Boolean,
    dockSelectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    onOpenSettings: () -> Unit,
    onSettingsDetailChanged: (Boolean) -> Unit,
    settingsOverlayVisible: Boolean,
    onSettingsOverlayVisibilityChange: (Boolean) -> Unit,
    showDock: Boolean = true,
    onUiModeChange: (AppUiMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollBehavior = MiuixScrollBehavior()
    var settingsBackProgress by remember { mutableFloatStateOf(0f) }
    var settingsBackDirection by remember { mutableFloatStateOf(1f) }
    val pageTitle = if (showSettings) "设置" else selectedTab.title
    var playerVisible by remember { mutableStateOf(false) }
    val backdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val items = remember {
        listOf(
            LiquidGlassDockItem(
                icon = Icons.Rounded.Home,
                label = AppTab.Home.label,
                contentDescription = AppTab.Home.label,
            ),
            LiquidGlassDockItem(
                icon = Icons.Rounded.PlayArrow,
                label = AppTab.Dynamic.label,
                contentDescription = AppTab.Dynamic.label,
            ),
            LiquidGlassDockItem(
                icon = Icons.Rounded.FavoriteBorder,
                label = AppTab.Following.label,
                contentDescription = AppTab.Following.label,
            ),
            LiquidGlassDockItem(
                icon = Icons.Rounded.Person,
                label = AppTab.Profile.label,
                contentDescription = AppTab.Profile.label,
            ),
        )
    }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val shellWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
        MiuixScaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                if (!playerVisible && (showSettings || (selectedTab != AppTab.Home && selectedTab != AppTab.Profile))) {
                    GlassTopAppBar(
                        title = pageTitle,
                        largeTitle = pageTitle,
                        scrollBehavior = scrollBehavior,
                        progressiveBlur = true,
                        backdrop = backdrop,
                    )
                }
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(backdrop)
                    .background(MiuixTheme.colorScheme.surface),
            ) {
                MiuixPageContent(
                    selectedTab = selectedTab,
                    showSettings = showSettings,
                    modifier = Modifier.padding(innerPadding),
                    scrollBehavior = scrollBehavior,
                    onOpenSettings = onOpenSettings,
                    onSettingsDetailChanged = onSettingsDetailChanged,
                    onBackGestureProgress = { progress, direction ->
                        settingsBackProgress = progress
                        settingsBackDirection = direction
                    },
                    onOverlayVisibilityChanged = onSettingsOverlayVisibilityChange,
                    onUiModeChange = onUiModeChange,
                    onPlayerVisibilityChanged = { playerVisible = it },
                    onSelectTab = onSelectTab,
                    backdrop = backdrop,
                )
            }
        }

        if (showDock && !settingsOverlayVisible && !playerVisible) {
            LiquidGlassDock(
                items = items,
                selectedIndex = AppTab.entries.indexOf(dockSelectedTab),
                onSelect = { index ->
                    onSelectTab(AppTab.entries.getOrElse(index) { AppTab.Home })
                },
                backdrop = backdrop,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .graphicsLayer {
                        // The dock is a sibling of SettingsScreen's page layers.
                        // Mirror the detail-page predictive-back transform so the
                        // glass capsule and lens travel with the page instead of
                        // appearing pinned to the physical bottom edge.
                        translationX = shellWidthPx * settingsBackProgress * settingsBackDirection
                        scaleX = 1f - 0.012f * settingsBackProgress
                        scaleY = 1f - 0.012f * settingsBackProgress
                    },
            )
        }
    }
}

@Composable
private fun MiuixPageContent(
    selectedTab: AppTab,
    showSettings: Boolean,
    modifier: Modifier,
    scrollBehavior: ScrollBehavior,
    onOpenSettings: () -> Unit,
    onSettingsDetailChanged: (Boolean) -> Unit,
    onBackGestureProgress: (Float, Float) -> Unit,
    onOverlayVisibilityChanged: (Boolean) -> Unit,
    onUiModeChange: (AppUiMode) -> Unit,
    onPlayerVisibilityChanged: (Boolean) -> Unit = {},
    onSelectTab: (AppTab) -> Unit,
    backdrop: Backdrop,
) {
    // Keep the personal center composed while other bottom tabs are displayed.
    // This preserves account/profile/count state and prevents re-fetching on return.
    Box(modifier = modifier.fillMaxSize()) {
        MineScreen(
            modifier = Modifier.fillMaxSize(),
            onOpenSettings = onOpenSettings,
            onPlayerVisibilityChanged = onPlayerVisibilityChanged,
            backdrop = backdrop,
            isActive = selectedTab == AppTab.Profile && !showSettings,
        )

        if (showSettings || selectedTab != AppTab.Profile) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.surface),
            ) {
                when {
                    showSettings -> SettingsScreen(
                        uiMode = AppUiMode.Miuix,
                        onUiModeChange = onUiModeChange,
                        onCategoryDetailChanged = onSettingsDetailChanged,
                        onBackGestureProgress = onBackGestureProgress,
                        onOverlayVisibilityChanged = onOverlayVisibilityChanged,
                        modifier = Modifier.fillMaxSize(),
                    )
                    selectedTab == AppTab.Home -> HomeScreen(
                        modifier = Modifier.fillMaxSize(),
                        scrollBehavior = scrollBehavior,
                        onPlayerVisibilityChanged = onPlayerVisibilityChanged,
                        onOpenMine = { onSelectTab(AppTab.Profile) },
                    )
                    else -> PlaceholderScreen(
                        title = selectedTab.title,
                        description = selectedTab.description,
                        modifier = Modifier.fillMaxSize(),
                        scrollBehavior = scrollBehavior,
                    )
                }
            }
        }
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
    settingsOverlayVisible: Boolean,
    onSettingsOverlayVisibilityChange: (Boolean) -> Unit,
    onSelectTab: (AppTab) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    onUiModeChange: (AppUiMode) -> Unit,
) {
    var settingsDetailOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showSettings) {
        if (!showSettings) settingsDetailOpen = false
    }
    val backEnabled = if (showSettings) !settingsDetailOpen else selectedTab != AppTab.Home
    val backProgress = remember { Animatable(0f) }
    var backGestureActive by remember { mutableStateOf(false) }
    var backSwipeDirection by remember { mutableFloatStateOf(1f) }

    PredictiveBackHandler(enabled = backEnabled) { events ->
        backGestureActive = true
        try {
            events.collect { event ->
                backSwipeDirection = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                backProgress.snapTo(event.progress)
            }
            backProgress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 900f))
            onBack()
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                backProgress.animateTo(
                    0f,
                    spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
                )
            }
            throw cancelled
        } finally {
            backGestureActive = false
            backProgress.snapTo(0f)
        }
    }

    val backTargetTab = if (showSettings) selectedTab else AppTab.Home
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val progress = if (backGestureActive) backProgress.value.coerceIn(0f, 1f) else 0f
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }

        if (backGestureActive) {
            MaterialShellLayer(
                selectedTab = backTargetTab,
                showSettings = false,
                onSelectTab = onSelectTab,
                onOpenSettings = onOpenSettings,
                onSettingsDetailChanged = {},
                settingsOverlayVisible = false,
                onSettingsOverlayVisibilityChange = {},
                onUiModeChange = onUiModeChange,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = -backSwipeDirection * widthPx * 0.25f * (1f - progress)
                        scaleX = 0.96f + 0.04f * progress
                        scaleY = 0.96f + 0.04f * progress
                        alpha = 0.92f + 0.08f * progress
                    },
            )
        }

        MaterialShellLayer(
            selectedTab = selectedTab,
            showSettings = showSettings,
            onSelectTab = onSelectTab,
            onOpenSettings = onOpenSettings,
            onSettingsDetailChanged = { settingsDetailOpen = it },
            settingsOverlayVisible = settingsOverlayVisible,
            onSettingsOverlayVisibilityChange = onSettingsOverlayVisibilityChange,
            onUiModeChange = onUiModeChange,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = backSwipeDirection * widthPx * progress
                    alpha = 1f
                    shadowElevation = 14.dp.toPx() * (1f - progress)
                },
        )
    }
}

@Composable
private fun MaterialShellLayer(
    selectedTab: AppTab,
    showSettings: Boolean,
    onSelectTab: (AppTab) -> Unit,
    onOpenSettings: () -> Unit,
    onSettingsDetailChanged: (Boolean) -> Unit,
    settingsOverlayVisible: Boolean,
    onSettingsOverlayVisibilityChange: (Boolean) -> Unit,
    onUiModeChange: (AppUiMode) -> Unit,
    modifier: Modifier = Modifier,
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
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            if (showSettings || (selectedTab != AppTab.Home && selectedTab != AppTab.Profile)) Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(pageTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text("Android 17 · Material 3 Expressive", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        bottomBar = {
            if (!settingsOverlayVisible) NavigationBar {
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
        MaterialPageContent(
            selectedTab = selectedTab,
            showSettings = showSettings,
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            onOpenSettings = onOpenSettings,
            onSettingsDetailChanged = onSettingsDetailChanged,
            onOverlayVisibilityChanged = onSettingsOverlayVisibilityChange,
            onUiModeChange = onUiModeChange,
        )
    }
}

@Composable
private fun MaterialPageContent(
    selectedTab: AppTab,
    showSettings: Boolean,
    modifier: Modifier,
    onOpenSettings: () -> Unit,
    onSettingsDetailChanged: (Boolean) -> Unit,
    onOverlayVisibilityChanged: (Boolean) -> Unit,
    onUiModeChange: (AppUiMode) -> Unit,
) {
    when {
        showSettings -> SettingsScreen(
            uiMode = AppUiMode.Material,
            onUiModeChange = onUiModeChange,
            onCategoryDetailChanged = onSettingsDetailChanged,
            onOverlayVisibilityChanged = onOverlayVisibilityChanged,
            modifier = modifier,
        )
        selectedTab == AppTab.Home -> MaterialHomeScreen(modifier)
        selectedTab == AppTab.Profile -> MaterialProfileScreen(modifier = modifier, onOpenSettings = onOpenSettings)
        else -> MaterialPlaceholderScreen(title = selectedTab.title, description = selectedTab.description, modifier = modifier)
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
