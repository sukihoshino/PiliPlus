package dev.sukihoshino.piliplus.miuix.ui.screen

import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import coil3.compose.AsyncImage
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Message
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.Dispatchers
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sukihoshino.piliplus.miuix.data.BiliUser
import dev.sukihoshino.piliplus.miuix.data.BilibiliLoginRepository
import dev.sukihoshino.piliplus.miuix.data.BilibiliMineRepository
import dev.sukihoshino.piliplus.miuix.data.HomeVideo
import dev.sukihoshino.piliplus.miuix.data.MineEntry
import dev.sukihoshino.piliplus.miuix.data.MineContentCounts
import dev.sukihoshino.piliplus.miuix.data.MineSection
import dev.sukihoshino.piliplus.miuix.ui.components.PiliPlusCard
import dev.sukihoshino.piliplus.miuix.ui.theme.PiliPlusUiTokens
import dev.sukihoshino.piliplus.miuix.ui.theme.AppThemeMode
import dev.sukihoshino.piliplus.miuix.ui.theme.LocalAppThemeMode
import dev.sukihoshino.piliplus.miuix.ui.theme.LocalAppThemeModeChange
import dev.sukihoshino.piliplus.miuix.ui.theme.AppUiMode
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

private data class MineShortcut(
    val title: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val section: MineSection,
)

private data class MinePreviewSection(
    val title: String,
    val subtitle: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val section: MineSection,
)

@Composable
fun MineScreen(
    modifier: Modifier = Modifier,
    onOpenSettings: () -> Unit,
    uiMode: AppUiMode = AppUiMode.Miuix,
    onUiModeChange: (AppUiMode) -> Unit = {},
    onPlayerVisibilityChanged: (Boolean) -> Unit = {},
    backdrop: top.yukonga.miuix.kmp.blur.Backdrop? = null,
    isActive: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appThemeMode = LocalAppThemeMode.current
    val onAppThemeModeChange = LocalAppThemeModeChange.current
    var exportingLogs by remember { mutableStateOf(false) }
    val logExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                exportingLogs = true
                try {
                    val logs = withContext(Dispatchers.IO) { collectPiliPlusAppLogs() }
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri)
                            ?: error("无法创建日志文件")
                        output.bufferedWriter(Charsets.UTF_8).use { it.write(logs) }
                    }
                    Toast.makeText(context, "应用日志已导出", Toast.LENGTH_SHORT).show()
                } catch (failure: Exception) {
                    Toast.makeText(
                        context,
                        "日志导出失败：${failure.message ?: "未知错误"}",
                        Toast.LENGTH_LONG,
                    ).show()
                } finally {
                    exportingLogs = false
                }
            }
        }
    }
    var anonymousMode by remember { mutableStateOf(false) }
    var showLogin by remember { mutableStateOf(false) }
    var loggedUser by remember { mutableStateOf<BiliUser?>(null) }
    var contentCounts by remember { mutableStateOf<MineContentCounts?>(null) }
    var contentCountsLoading by remember { mutableStateOf(false) }
    var activeSection by remember { mutableStateOf<MineSection?>(null) }
    var pendingSection by remember { mutableStateOf<MineSection?>(null) }
    var folderId by remember { mutableStateOf<Long?>(null) }
    var folderType by remember { mutableStateOf(0) }
    var folderTitle by remember { mutableStateOf("") }
    var entries by remember { mutableStateOf<List<MineEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var hasMore by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf(1) }
    var historyMax by remember { mutableStateOf(0L) }
    var historyViewAt by remember { mutableStateOf(0L) }
    var dynamicOffset by remember { mutableStateOf("") }
    var reloadKey by remember { mutableStateOf(0) }
    var selectedVideo by remember { mutableStateOf<HomeVideo?>(null) }
    var selectedProfileMid by remember { mutableStateOf<Long?>(null) }
    var profile by remember { mutableStateOf<dev.sukihoshino.piliplus.miuix.data.BiliProfile?>(null) }
    var profileVideos by remember { mutableStateOf<List<MineEntry>>(emptyList()) }
    var profilePage by remember { mutableIntStateOf(1) }
    var profileHasMore by remember { mutableStateOf(false) }
    var profileLoading by remember { mutableStateOf(false) }
    var profileError by remember { mutableStateOf<String?>(null) }
    var profileRelationSection by remember { mutableStateOf<MineSection?>(null) }
    var profileRelationEntries by remember { mutableStateOf<List<MineEntry>>(emptyList()) }
    var profileRelationPage by remember { mutableIntStateOf(1) }
    var profileRelationHasMore by remember { mutableStateOf(false) }
    val backProgress = remember { Animatable(0f) }
    var backGestureActive by remember { mutableStateOf(false) }
    var backSwipeDirection by remember { mutableStateOf(1f) }
    val sectionListState = rememberLazyListState()
    val profileListState = rememberLazyListState()

    LaunchedEffect(activeSection, hasMore, loading, entries.size) {
        if (activeSection == null || !hasMore || loading) return@LaunchedEffect
        snapshotFlow {
            val info = sectionListState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            last to info.totalItemsCount
        }.collect { (last, total) ->
            if (total > 0 && last >= total - 3 && hasMore && !loading) page++
        }
    }

    LaunchedEffect(selectedProfileMid, profileRelationSection, profileRelationHasMore, profileHasMore, profileLoading) {
        if (selectedProfileMid == null || profileLoading) return@LaunchedEffect
        snapshotFlow {
            val info = profileListState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) to info.totalItemsCount
        }.collect { (last, total) ->
            if (total > 0 && last >= total - 3 && !profileLoading) {
                if (profileRelationSection == null && profileHasMore) profilePage++
                else if (profileRelationSection != null && profileRelationHasMore) profileRelationPage++
            }
        }
    }

    LaunchedEffect(Unit) {
        loggedUser = BilibiliLoginRepository.currentUser(context)
    }

    LaunchedEffect(loggedUser?.mid) {
        val mid = loggedUser?.mid?.toLongOrNull() ?: run {
            contentCounts = null
            return@LaunchedEffect
        }
        contentCountsLoading = true
        contentCounts = runCatching { BilibiliMineRepository.loadContentCounts(context, mid) }.getOrNull()
        contentCountsLoading = false
    }

    fun handleNestedBack() {
        when {
            showLogin -> showLogin = false
            selectedVideo != null -> selectedVideo = null
            selectedProfileMid != null -> {
                selectedProfileMid = null
                profileRelationSection = null
                profileRelationEntries = emptyList()
                profileRelationPage = 1
                profile = null
                profileVideos = emptyList()
                profilePage = 1
            }
            folderId != null -> {
                folderId = null
                folderTitle = ""
                folderType = 0
                entries = emptyList()
                page = 1
                reloadKey++
            }
            activeSection != null -> {
                activeSection = null
                entries = emptyList()
                page = 1
            }
        }
    }

    val canHandleNestedBack = showLogin || selectedVideo != null ||
        selectedProfileMid != null || folderId != null || activeSection != null

    PredictiveBackHandler(enabled = isActive && canHandleNestedBack) { events ->
        backGestureActive = true
        try {
            events.collect { event ->
                backSwipeDirection = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) -1f else 1f
                backProgress.snapTo(event.progress)
            }
            backProgress.animateTo(1f, spring(dampingRatio = 1f, stiffness = 900f))
            backGestureActive = false
            handleNestedBack()
        } catch (cancelled: CancellationException) {
            withContext(NonCancellable) {
                backProgress.animateTo(
                    0f,
                    spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow),
                )
            }
            throw cancelled
        } finally {
            backGestureActive = false
            backProgress.snapTo(0f)
        }
    }

    LaunchedEffect(selectedProfileMid, profilePage, profileRelationSection, profileRelationPage) {
        val mid = selectedProfileMid ?: return@LaunchedEffect
        profileLoading = true
        profileError = null
        try {
            if (profile == null) profile = BilibiliMineRepository.loadProfile(context, mid)
            if (profileRelationSection == null) {
                if (profilePage == 1) profileVideos = emptyList()
                val result = BilibiliMineRepository.loadUserArchives(context, mid, profilePage)
                profileVideos = if (profilePage == 1) result.items else profileVideos + result.items
                profileHasMore = result.hasMore
            } else {
                if (profileRelationPage == 1) profileRelationEntries = emptyList()
                val result = BilibiliMineRepository.load(context, profileRelationSection!!, mid, profileRelationPage)
                profileRelationEntries = if (profileRelationPage == 1) result.items else profileRelationEntries + result.items
                profileRelationHasMore = result.hasMore
            }
        } catch (failure: Exception) {
            profileError = failure.message ?: "用户主页加载失败"
        } finally {
            profileLoading = false
        }
    }

    LaunchedEffect(selectedVideo != null, showLogin, isActive) {
        onPlayerVisibilityChanged(isActive && (selectedVideo != null || showLogin))
    }

    LaunchedEffect(activeSection, folderId, page, reloadKey, loggedUser?.mid) {
        val section = activeSection ?: return@LaunchedEffect
        if (section != MineSection.Offline && loggedUser == null) {
            entries = emptyList()
            errorMessage = "请先登录 Bilibili 账号"
            return@LaunchedEffect
        }
        loading = true
        errorMessage = null
        try {
            val result = BilibiliMineRepository.load(
                context = context,
                section = section,
                mid = loggedUser?.mid?.toLongOrNull() ?: 0L,
                page = page,
                max = historyMax,
                viewAt = historyViewAt,
                folderId = folderId,
                folderType = folderType,
                offset = dynamicOffset,
            )
            entries = if (page == 1) result.items else entries + result.items
            hasMore = result.hasMore
            if (section == MineSection.History) {
                historyMax = result.nextMax
                historyViewAt = result.nextViewAt
            }
            if (section == MineSection.Dynamic) dynamicOffset = result.nextOffset
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            errorMessage = failure.message ?: "加载失败，请稍后重试"
        } finally {
            loading = false
        }
    }

    val shortcuts = remember {
        listOf(
            MineShortcut("离线缓存", Icons.Rounded.Download, MineSection.Offline),
            MineShortcut("观看记录", Icons.Rounded.History, MineSection.History),
            MineShortcut("我的订阅", Icons.Rounded.BookmarkBorder, MineSection.Subscriptions),
            MineShortcut("稍后再看", Icons.Rounded.FavoriteBorder, MineSection.Later),
        )
    }
    val sections = remember {
        listOf(
            MinePreviewSection("收藏", "收藏夹与收藏的视频", Icons.Rounded.FavoriteBorder, MineSection.Favorites),
            MinePreviewSection("历史记录", "最近观看的视频", Icons.Rounded.History, MineSection.History),
            MinePreviewSection("稍后再看", "保存待观看的内容", Icons.Rounded.BookmarkBorder, MineSection.Later),
            MinePreviewSection("订阅", "关注的合集与频道", Icons.Rounded.Person, MineSection.Subscriptions),
            MinePreviewSection("我的动态", "查看自己发布的图文、视频和动态", Icons.Rounded.Message, MineSection.Dynamic),
        )
    }

    fun openSection(section: MineSection) {
        if (section != MineSection.Offline && loggedUser == null) {
            pendingSection = section
            showLogin = true
            return
        }
        activeSection = section
        folderId = null
        folderType = 0
        folderTitle = ""
        entries = emptyList()
        page = 1
        historyMax = 0L
        historyViewAt = 0L
        dynamicOffset = ""
        errorMessage = null
        reloadKey++
    }

    fun openProfile(mid: Long) {
        if (mid <= 0L) return
        profileRelationSection = null
        profileRelationEntries = emptyList()
        profileRelationPage = 1
        selectedProfileMid = mid
        profile = null
        profileVideos = emptyList()
        profilePage = 1
        profileHasMore = false
        profileError = null
    }

    fun openEntry(entry: MineEntry) {
        if (entry.isFolder && entry.folderId > 0L) {
            folderId = entry.folderId
            folderType = entry.folderType
            folderTitle = entry.title
            entries = emptyList()
            page = 1
            reloadKey++
        } else if (entry.aid > 0L || entry.bvid.isNotBlank()) {
            selectedVideo = HomeVideo(
                aid = entry.aid,
                bvid = entry.bvid,
                cid = entry.cid,
                title = entry.title,
                cover = entry.cover,
                author = entry.subtitle.substringBefore(" · "),
                authorId = 0L,
                durationSeconds = 0,
                views = "",
                danmaku = "",
            )
        } else if (entry.isUser && entry.userMid > 0L) {
            openProfile(entry.userMid)
        } else if (entry.localPath.isNotBlank()) {
            Toast.makeText(context, "本地缓存文件：${entry.localPath}", Toast.LENGTH_SHORT).show()
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(LocalDensity.current) { maxWidth.toPx() }
        if (backGestureActive) {
            Box(
                modifier = Modifier.fillMaxSize()
                    .graphicsLayer { alpha = (backProgress.value * 0.96f).coerceIn(0f, 0.96f) },
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("我的", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                    PiliPlusCard(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (!loggedUser?.face.isNullOrBlank()) {
                                AsyncImage(
                                    model = loggedUser?.face,
                                    contentDescription = null,
                                    modifier = Modifier.size(48.dp).clip(CircleShape),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(loggedUser?.name ?: "点击登录", fontSize = 16.sp, color = MiuixTheme.colorScheme.onSurface)
                                Text("账号与个人内容", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            }
                        }
                    }
                }
            }
        }
        Box(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val progress = if (backGestureActive) backProgress.value.coerceIn(0f, 1f) else 0f
                translationX = widthPx * progress * backSwipeDirection
                scaleX = 1f - 0.035f * progress
                scaleY = 1f - 0.035f * progress
            },
        ) {
    if (showLogin) {
        LoginScreen(
            modifier = modifier,
            backdrop = backdrop,
            onDismiss = { showLogin = false },
            onLoggedIn = { user ->
                loggedUser = user
                showLogin = false
                pendingSection?.let { section ->
                    pendingSection = null
                    openSection(section)
                }
                reloadKey++
            },
        )
    } else if (selectedVideo != null) {
        VideoPlayerScreen(
            video = selectedVideo!!,
            onBack = { selectedVideo = null },
            modifier = modifier,
        )
    } else if (selectedProfileMid != null) {
        LazyColumn(
            state = profileListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = PiliPlusUiTokens.PageHorizontalPadding,
                top = 8.dp,
                end = PiliPlusUiTokens.PageHorizontalPadding,
                bottom = 116.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MineHeaderAction(Icons.Rounded.ArrowBack, "返回", ::handleNestedBack)
                    Text(profile?.name ?: "用户主页", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                    Spacer(Modifier.weight(1f))
                    Text("UID ${selectedProfileMid}", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                }
            }
            item {
                PiliPlusCard(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!profile?.face.isNullOrBlank()) {
                            AsyncImage(
                                model = profile?.face,
                                contentDescription = "用户头像",
                                modifier = Modifier.size(64.dp).clip(CircleShape),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Box(
                                modifier = Modifier.size(64.dp).clip(CircleShape)
                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(30.dp)) }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(profile?.name ?: if (profileLoading) "正在加载用户资料…" else "用户主页", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                            Text("LV.${profile?.level ?: 0} · UID ${profile?.mid ?: selectedProfileMid}", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                    }
                    if (!profile?.sign.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(profile?.sign.orEmpty(), fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
            }
            item {
                PiliPlusCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MineStat("关注", profile?.following?.toString() ?: "--") {
                            profileRelationSection = MineSection.Following
                            profileRelationPage = 1
                            profileRelationEntries = emptyList()
                        }
                        MineStat("粉丝", profile?.followers?.toString() ?: "--") {
                            profileRelationSection = MineSection.Followers
                            profileRelationPage = 1
                            profileRelationEntries = emptyList()
                        }
                        MineStat("投稿", profile?.archiveCount?.toString() ?: "--") {
                            profileRelationSection = null
                            profilePage = 1
                        }
                        MineStat("获赞", profile?.likes?.toString() ?: "--") {}
                    }
                }
            }
            if (profileError != null) {
                item { Text(profileError ?: "用户主页加载失败", color = MiuixTheme.colorScheme.primary, fontSize = 12.sp) }
            }
            item {
                Text(if (profileRelationSection == MineSection.Following) "关注列表" else if (profileRelationSection == MineSection.Followers) "粉丝列表" else "投稿视频", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
            }
            if (profileVideos.isEmpty() && profileLoading) {
                item { androidx.compose.material3.CircularProgressIndicator() }
            }
            items(if (profileRelationSection == null) profileVideos else profileRelationEntries, key = { it.id }) { entry ->
                val relationMode = profileRelationSection != null
                PiliPlusCard(
                    modifier = Modifier.fillMaxWidth().clickable {
                        if (relationMode && entry.userMid > 0L) {
                            openProfile(entry.userMid)
                        } else if (entry.aid > 0L || entry.bvid.isNotBlank()) {
                            selectedVideo = HomeVideo(
                                aid = entry.aid, bvid = entry.bvid, cid = entry.cid,
                                title = entry.title, cover = entry.cover,
                                author = profile?.name.orEmpty(), authorId = selectedProfileMid ?: 0L,
                                durationSeconds = 0, views = entry.subtitle.substringBefore(" · "), danmaku = "",
                            )
                        }
                    },
                    contentPadding = 12.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AsyncImage(
                            model = entry.cover,
                            contentDescription = null,
                            modifier = Modifier.size(if (relationMode) 52.dp else 112.dp, if (relationMode) 52.dp else 70.dp).clip(if (relationMode) CircleShape else RoundedCornerShape(9.dp)),
                            contentScale = ContentScale.Crop,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(entry.title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = MiuixTheme.colorScheme.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(entry.subtitle, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                        if (relationMode) Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
            }
            if ((if (profileRelationSection == null) profileHasMore else profileRelationHasMore)) {
                item {
                    PiliPlusCard(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !profileLoading) {
                            if (profileRelationSection == null) profilePage++ else profileRelationPage++
                        },
                        contentPadding = 13.dp,
                    ) {
                        Text(if (profileLoading) "加载中…" else "加载更多", modifier = Modifier.align(Alignment.CenterHorizontally), color = MiuixTheme.colorScheme.primary, fontSize = 13.sp)
                    }
                }
            }
        }
    } else if (activeSection != null) {
        val title = if (folderId != null) folderTitle else activeSection!!.title
        LazyColumn(
            state = sectionListState,
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = PiliPlusUiTokens.PageHorizontalPadding,
                top = 8.dp,
                end = PiliPlusUiTokens.PageHorizontalPadding,
                bottom = 116.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MineHeaderAction(Icons.Rounded.ArrowBack, "返回") {
                        if (folderId != null) {
                            folderId = null
                            folderTitle = ""
                            folderType = 0
                            entries = emptyList()
                            page = 1
                            reloadKey++
                        } else {
                            activeSection = null
                        }
                    }
                    Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                    Spacer(Modifier.weight(1f))
                    MineHeaderAction(Icons.Rounded.Refresh, "刷新") {
                        entries = emptyList()
                        page = 1
                        historyMax = 0L
                        historyViewAt = 0L
                        dynamicOffset = ""
                        reloadKey++
                    }
                }
            }
            if (activeSection == MineSection.Offline) {
                item {
                    Text(
                        "此处读取 PiliPlus MIUIX 原生缓存目录中的视频文件。原版 Flutter 下载队列和下载任务格式尚未接入原生存储。",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
            }
            if (errorMessage != null) {
                item {
                    PiliPlusCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                        Text(errorMessage ?: "加载失败", color = MiuixTheme.colorScheme.onSurface, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "点击重试",
                            color = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.clickable { reloadKey++ },
                        )
                    }
                }
            }
            if (entries.isEmpty() && loading) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.CircularProgressIndicator()
                    }
                }
            } else if (entries.isEmpty() && errorMessage == null) {
                item {
                    PiliPlusCard(modifier = Modifier.fillMaxWidth(), contentPadding = 20.dp) {
                        Text(
                            when (activeSection) {
                                MineSection.Offline -> "还没有离线缓存"
                                MineSection.Favorites -> "这个收藏夹暂时没有内容"
                                MineSection.History -> "暂无观看记录"
                                MineSection.Later -> "稍后再看列表为空"
                                MineSection.Subscriptions -> "暂无订阅"
                                MineSection.Dynamic -> "暂时没有动态"
                                MineSection.Following -> "暂时没有关注用户"
                                MineSection.Followers -> "暂时没有粉丝"
                                null -> "暂无内容"
                            },
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            fontSize = 14.sp,
                        )
                    }
                }
            }
            items(entries, key = { it.id }) { entry ->
                PiliPlusCard(
                    modifier = Modifier.fillMaxWidth().clickable { openEntry(entry) },
                    contentPadding = 12.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (entry.cover.isNotBlank()) {
                            AsyncImage(
                                model = entry.cover,
                                contentDescription = null,
                                modifier = Modifier.size(width = 112.dp, height = 70.dp).clip(RoundedCornerShape(9.dp)),
                                contentScale = ContentScale.Crop,
                            )
                        } else {
                            Box(
                                modifier = Modifier.size(width = 112.dp, height = 70.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    if (entry.localPath.isNotBlank()) Icons.Rounded.Download else Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.primary,
                                    modifier = Modifier.size(25.dp),
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                entry.title,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (entry.subtitle.isNotBlank()) {
                                Text(
                                    entry.subtitle,
                                    fontSize = 11.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
            }
            if (hasMore) {
                item {
                    PiliPlusCard(
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !loading) { page++ },
                        contentPadding = 13.dp,
                    ) {
                        Text(
                            if (loading) "加载中…" else "加载更多",
                            color = MiuixTheme.colorScheme.primary,
                            fontSize = 13.sp,
                            modifier = Modifier.align(Alignment.CenterHorizontally),
                        )
                    }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = PiliPlusUiTokens.PageHorizontalPadding,
                top = 8.dp,
                end = PiliPlusUiTokens.PageHorizontalPadding,
                bottom = 116.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MineHeaderAction(Icons.Rounded.Search, "搜索") {
                        Toast.makeText(context, "搜索功能正在迁移中", Toast.LENGTH_SHORT).show()
                    }
                    MineHeaderAction(Icons.Rounded.Message, "消息") {
                        Toast.makeText(context, "消息功能正在迁移中", Toast.LENGTH_SHORT).show()
                    }
                    MineHeaderAction(
                        if (anonymousMode) Icons.Rounded.VisibilityOff else Icons.Rounded.Person,
                        if (anonymousMode) "退出无痕模式" else "无痕模式",
                    ) { anonymousMode = !anonymousMode }
                    MineHeaderAction(Icons.Rounded.SwapHoriz, "切换账号") { showLogin = true }
                    MineHeaderAction(Icons.Rounded.Settings, "设置", onOpenSettings)
                }
            }
            item {
                PiliPlusCard(
                    modifier = Modifier.fillMaxWidth().clickable(enabled = !exportingLogs) {
                        logExportLauncher.launch("PiliPlus-Log-${SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())}.txt")
                    },
                    contentPadding = 14.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Download,
                            contentDescription = null,
                            tint = MiuixTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                if (exportingLogs) "正在导出应用日志…" else "导出应用日志（临时）",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Text(
                                "无需 Root，导出当前应用进程的完整日志（含 MPV），保存为 TXT",
                                fontSize = 11.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        if (exportingLogs) {
                            androidx.compose.material3.CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                    }
                }
            }
            item {
                PiliPlusCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                "主题模式",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.onSurface,
                            )
                            Text(
                                "浅色、深色或跟随系统；与 MIUIX / Material 页面风格独立",
                                fontSize = 11.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AppThemeMode.entries.forEach { mode ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (appThemeMode == mode) {
                                                MiuixTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            } else {
                                                MiuixTheme.colorScheme.surfaceContainerHigh
                                            },
                                        )
                                        .clickable { onAppThemeModeChange(mode) }
                                        .padding(vertical = 11.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        mode.label,
                                        fontSize = 12.sp,
                                        fontWeight = if (appThemeMode == mode) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (appThemeMode == mode) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            item {
                PiliPlusCard(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            val mid = loggedUser?.mid?.toLongOrNull()
                            if (mid != null && mid > 0L) openProfile(mid) else showLogin = true
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier.size(58.dp).clip(CircleShape)
                                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!loggedUser?.face.isNullOrBlank()) {
                                AsyncImage(
                                    model = loggedUser?.face,
                                    contentDescription = "头像",
                                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                    modifier = Modifier.size(34.dp),
                                )
                            }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(loggedUser?.name ?: "点击登录", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                            Text(loggedUser?.let { "UID：${it.mid}" } ?: "登录后查看个人信息与云端数据", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MineStat("动态", loggedUser?.dynamicCount?.toString() ?: "--") { openSection(MineSection.Dynamic) }
                        MineStat("关注", loggedUser?.following?.toString() ?: "--") { openSection(MineSection.Following) }
                        MineStat("粉丝", loggedUser?.follower?.toString() ?: "--") { openSection(MineSection.Followers) }
                    }
                }
            }
            item {
                PiliPlusCard(modifier = Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        shortcuts.forEach { shortcut ->
                            Column(
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .clickable { openSection(shortcut.section) }.padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Icon(shortcut.icon, contentDescription = shortcut.title, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
                                Text(shortcut.title, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurface, maxLines = 1)
                            }
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("我的内容", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "全部",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.clickable { openSection(MineSection.Favorites) },
                    )
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.size(17.dp))
                }
            }
            items(sections) { section ->
                PiliPlusCard(
                    modifier = Modifier.fillMaxWidth().clickable { openSection(section.section) },
                    contentPadding = 14.dp,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(section.icon, contentDescription = null, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(section.title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MiuixTheme.colorScheme.onSurface)
                            Text(section.subtitle, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        }
                        if (section.section != MineSection.History && section.section != MineSection.Dynamic) {
                            Text(
                                when {
                                    loggedUser == null -> "—"
                                    contentCountsLoading -> "…"
                                    else -> when (section.section) {
                                        MineSection.Favorites -> contentCounts?.favorites?.toString() ?: "—"
                                        MineSection.Later -> contentCounts?.later?.toString() ?: "—"
                                        MineSection.Subscriptions -> contentCounts?.subscriptions?.toString() ?: "—"
                                        else -> "—"
                                    }
                                },
                                fontSize = 11.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
        }
    }
}

@Composable
private fun MineHeaderAction(
    image: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier.size(38.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(image, contentDescription = description, tint = MiuixTheme.colorScheme.onSurface, modifier = Modifier.size(21.dp))
    }
}

@Composable
private fun MineStat(title: String, value: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(value, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
        Text(title, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
    }
}

private fun collectPiliPlusAppLogs(): String {
    val pid = android.os.Process.myPid()
    val process = ProcessBuilder(
        "/system/bin/logcat",
        "-d",
        "-b", "all",
        "-v", "threadtime",
        "--pid=$pid",
    )
        .redirectErrorStream(true)
        .start()
    val raw = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
    val exitCode = process.waitFor()
    if (exitCode != 0) {
        throw IllegalStateException(raw.takeLast(1200).ifBlank { "读取应用自身日志失败（exit=$exitCode）" })
    }
    if (raw.isBlank()) {
        throw IllegalStateException("当前进程没有可导出的日志，请先复现一次问题再导出")
    }
    val redacted = Regex("(?i)(SESSDATA|bili_jct|DedeUserID|access_token|refresh_token|access_key|csrf|cookie)\\s*[=:]\\s*[^\\s&;,]+")
        .replace(raw) { match -> match.groupValues[1] + "=<已遮挡>" }
        .let { text ->
            Regex("(?i)(authorization\\s*:\\s*(?:bearer|basic)\\s+)[^\\s]+")
                .replace(text) { match -> match.groupValues[1] + "<已遮挡>" }
        }
    return buildString {
        appendLine("PiliPlus MIUIX application log")
        appendLine("PID: $pid")
        appendLine("Captured epoch millis: " + System.currentTimeMillis())
        appendLine("Buffers: all; filtered to this app process PID (no root)")
        appendLine("Sensitive values are redacted where recognized.")
        appendLine("--------------------------------------------------")
        append(redacted)
    }
}
