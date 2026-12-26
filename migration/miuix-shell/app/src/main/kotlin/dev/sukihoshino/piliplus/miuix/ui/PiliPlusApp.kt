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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import dev.sukihoshino.piliplus.miuix.ui.navigation.AppTab
import dev.sukihoshino.piliplus.miuix.ui.screen.HomeScreen
import dev.sukihoshino.piliplus.miuix.ui.screen.PlaceholderScreen
import dev.sukihoshino.piliplus.miuix.ui.screen.SettingsScreen
import dev.sukihoshino.piliplus.miuix.ui.theme.AppUiMode
import dev.sukihoshino.piliplus.miuix.ui.theme.PiliPlusUiTokens
import dev.sukihoshino.piliplus.miuix.ui.components.PiliPlusCard
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.material.GlassDefaults
import top.yukonga.miuix.kmp.material.GlassEdgeStrokes
import top.yukonga.miuix.kmp.material.GlassShape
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

private data class MiuixDockItem(val icon: ImageVector, val label: String)

@Composable
private fun MiuixPiliPlusShell(
    selectedTab: AppTab,
    showSettings: Boolean,
    onSelectTab: (AppTab) -> Unit,
    onOpenSettings: () -> Unit,
    onBack: () -> Unit,
    onUiModeChange: (AppUiMode) -> Unit,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val pageTitle = if (showSettings) "设置" else selectedTab.title
    val backdrop = rememberLayerBackdrop(backgroundColor = MiuixTheme.colorScheme.surface)
    val navigationItems = remember {
        listOf(
            MiuixDockItem(Icons.Rounded.Home, AppTab.Home.label),
            MiuixDockItem(Icons.Rounded.PlayArrow, AppTab.Dynamic.label),
            MiuixDockItem(Icons.Rounded.FavoriteBorder, AppTab.Following.label),
            MiuixDockItem(Icons.Rounded.Person, AppTab.Profile.label),
        )
    }
    val isDark = isSystemInDarkTheme()
    val dockMaterial = remember(isDark) { GlassMaterials.puredThinGlass(isDark).copy(blurRadius = 32.dp) }
    var settingsDetailOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showSettings) {
        if (!showSettings) settingsDetailOpen = false
    }
    // The inner settings page owns Back while it is active; the shell owns it otherwise.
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
            backProgress.animateTo(1f, tween(durationMillis = 150))
            onBack()
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                backProgress.animateTo(0f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMedium))
            }
            throw cancelled
        } finally {
            backGestureActive = false
            backProgress.snapTo(0f)
        }
    }

    val backTargetTab = if (showSettings) selectedTab else AppTab.Home
    val displayPageTitle = if (backGestureActive && backProgress.value > 0.12f) backTargetTab.title else pageTitle
    Box(modifier = Modifier.fillMaxSize()) {
        MiuixScaffold(
            topBar = {
                GlassTopAppBar(
                    title = displayPageTitle,
                    largeTitle = displayPageTitle,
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
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val p = if (backGestureActive) backProgress.value.coerceIn(0f, 1f) else 0f
                    val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
                    if (backGestureActive) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = 0.975f + 0.025f * p
                                    scaleY = 0.975f + 0.025f * p
                                    alpha = 0.82f + 0.18f * p
                                },
                        ) {
                            MiuixPageContent(
                                selectedTab = backTargetTab,
                                showSettings = false,
                                modifier = Modifier.padding(innerPadding),
                                scrollBehavior = MiuixScrollBehavior(),
                                onOpenSettings = onOpenSettings,
                                onSettingsDetailChanged = { settingsDetailOpen = it },
                                onUiModeChange = onUiModeChange,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = widthPx * 0.26f * p * backSwipeDirection
                                scaleX = 1f - 0.012f * p
                                scaleY = 1f - 0.012f * p
                                alpha = 1f - 0.018f * p
                                shape = RoundedCornerShape(18.dp * p)
                                clip = p > 0f
                                shadowElevation = 22.dp.toPx() * p
                            },
                    ) {
                        MiuixPageContent(
                            selectedTab = selectedTab,
                            showSettings = showSettings,
                            modifier = Modifier.padding(innerPadding),
                            scrollBehavior = scrollBehavior,
                            onOpenSettings = onOpenSettings,
                            onSettingsDetailChanged = { settingsDetailOpen = it },
                            onUiModeChange = onUiModeChange,
                        )
                    }
                }
            }
        }
        BoxWithConstraints(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 4.dp)
                .height(68.dp)
                .graphicsLayer {
                    val p = if (backGestureActive) backProgress.value.coerceIn(0f, 1f) else 0f
                    translationY = 10.dp.toPx() * p
                    alpha = 1f - 0.10f * p
                },
        ) {
            val slotWidth = maxWidth / navigationItems.size
            val navSelectedTab = if (backGestureActive && backProgress.value > 0.12f) backTargetTab else selectedTab
            val activeIndex = AppTab.entries.indexOf(navSelectedTab).coerceIn(0, navigationItems.lastIndex)
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * activeIndex + 3.dp,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium),
                label = "liquid-glass-nav-indicator",
            )
            val glassStyle = GlassDefaults.style(isDark)
            val outerStroke = if (isDark) GlassEdgeStrokes.MiddleDark else GlassEdgeStrokes.MiddleLight
            val activeStroke = if (isDark) GlassEdgeStrokes.BigDark else GlassEdgeStrokes.BigLight

            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(56.dp)
                    .glassPanel(
                        backdrop = backdrop,
                        shape = GlassShape(50.dp),
                        style = glassStyle,
                        material = dockMaterial,
                        stroke = outerStroke,
                        shadow = GlassShadows.Float,
                        shading = true,
                    ),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset(x = indicatorOffset)
                    .width(slotWidth - 6.dp)
                    .height(62.dp)
                    .glassPanel(
                        backdrop = backdrop,
                        shape = GlassShape(50.dp),
                        style = glassStyle,
                        material = dockMaterial.copy(blurRadius = 36.dp),
                        stroke = activeStroke,
                        shadow = GlassShadows.High,
                        shading = true,
                    ),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                navigationItems.forEachIndexed { index, item ->
                    val selected = index == activeIndex
                    val tint = if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelectTab(AppTab.entries.getOrElse(index) { AppTab.Home }) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        MiuixIcon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier.size(23.dp),
                        )
                        Spacer(Modifier.height(2.dp))
                        MiuixText(item.label, fontSize = 10.sp, color = tint, maxLines = 1)
                    }
                }
            }
        }    }
}

@Composable
private fun MiuixPageContent(
    selectedTab: AppTab,
    showSettings: Boolean,
    modifier: Modifier,
    scrollBehavior: ScrollBehavior,
    onOpenSettings: () -> Unit,
    onSettingsDetailChanged: (Boolean) -> Unit,
    onUiModeChange: (AppUiMode) -> Unit,
) {
    when {
        showSettings -> SettingsScreen(
            uiMode = AppUiMode.Miuix,
            onUiModeChange = onUiModeChange,
            onCategoryDetailChanged = onSettingsDetailChanged,
            modifier = modifier,
        )
        selectedTab == AppTab.Home -> HomeScreen(modifier = modifier, scrollBehavior = scrollBehavior)
        selectedTab == AppTab.Profile -> MiuixProfileScreen(modifier = modifier, onOpenSettings = onOpenSettings)
        else -> PlaceholderScreen(
            title = selectedTab.title,
            description = selectedTab.description,
            modifier = modifier,
            scrollBehavior = scrollBehavior,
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
    onBack: () -> Unit,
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
            backProgress.animateTo(1f, tween(durationMillis = 180))
            onBack()
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                backProgress.animateTo(0f, spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow))
            }
            throw cancelled
        } finally {
            backGestureActive = false
            backProgress.snapTo(0f)
        }
    }

    val backTargetTab = if (showSettings) selectedTab else AppTab.Home
    val displayPageTitle = if (backGestureActive && backProgress.value > 0.12f) backTargetTab.title else pageTitle
    val navSelectedTab = if (backGestureActive && backProgress.value > 0.12f) backTargetTab else selectedTab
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
                    Text(displayPageTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Text("Android 17 · Material 3 Expressive", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        bottomBar = {
            NavigationBar(
                modifier = Modifier.graphicsLayer {
                    val p = if (backGestureActive) backProgress.value.coerceIn(0f, 1f) else 0f
                    translationY = 12.dp.toPx() * p
                    alpha = 1f - 0.12f * p
                },
            ) {
                navItems.forEach { item ->
                    NavigationBarItem(
                        selected = navSelectedTab == item.tab,
                        onClick = { onSelectTab(item.tab) },
                        icon = { androidx.compose.material3.Icon(item.icon, contentDescription = item.tab.label) },
                        label = { Text(item.tab.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        BoxWithConstraints(Modifier.fillMaxSize().padding(innerPadding)) {
            val p = if (backGestureActive) backProgress.value.coerceIn(0f, 1f) else 0f
            val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
            if (backGestureActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .graphicsLayer {
                            scaleX = 0.91f + 0.09f * p
                            scaleY = 0.91f + 0.09f * p
                            alpha = 0.72f + 0.28f * p
                        },
                ) {
                    MaterialPageContent(
                        selectedTab = backTargetTab,
                        showSettings = false,
                        modifier = Modifier.fillMaxSize(),
                        onOpenSettings = onOpenSettings,
                        onSettingsDetailChanged = { settingsDetailOpen = it },
                        onUiModeChange = onUiModeChange,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .graphicsLayer {
                        translationX = widthPx * 0.24f * p * backSwipeDirection
                        scaleX = 1f - 0.055f * p
                        scaleY = 1f - 0.055f * p
                        alpha = 1f - 0.08f * p
                        shape = RoundedCornerShape(32.dp * p)
                        clip = p > 0f
                        shadowElevation = 12.dp.toPx() * p
                    },
            ) {
                MaterialPageContent(
                    selectedTab = selectedTab,
                    showSettings = showSettings,
                    modifier = Modifier.fillMaxSize(),
                    onOpenSettings = onOpenSettings,
                    onSettingsDetailChanged = { settingsDetailOpen = it },
                    onUiModeChange = onUiModeChange,
                )
            }
        }
    }
}

@Composable
private fun MaterialPageContent(
    selectedTab: AppTab,
    showSettings: Boolean,
    modifier: Modifier,
    onOpenSettings: () -> Unit,
    onSettingsDetailChanged: (Boolean) -> Unit,
    onUiModeChange: (AppUiMode) -> Unit,
) {
    when {
        showSettings -> SettingsScreen(
            uiMode = AppUiMode.Material,
            onUiModeChange = onUiModeChange,
            onCategoryDetailChanged = onSettingsDetailChanged,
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
