package dev.sukihoshino.piliplus.miuix.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Person
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.TextButton
import dev.sukihoshino.piliplus.miuix.data.BilibiliLoginRepository
import dev.sukihoshino.piliplus.miuix.data.BiliUser
import dev.sukihoshino.piliplus.miuix.data.BilibiliHomeRepository
import dev.sukihoshino.piliplus.miuix.data.BilibiliMineRepository
import dev.sukihoshino.piliplus.miuix.data.HomeVideo
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import dev.sukihoshino.piliplus.miuix.ui.components.PiliPlusCard
import dev.sukihoshino.piliplus.miuix.ui.theme.PiliPlusUiTokens

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    scrollBehavior: ScrollBehavior,
    onPlayerVisibilityChanged: (Boolean) -> Unit = {},
    onOpenMine: () -> Unit = {},
) {
    var videos by remember { mutableStateOf(BilibiliHomeRepository.cachedRecommendations()) }
    var selectedFeed by remember { mutableStateOf("推荐") }
    var hotPage by remember { mutableStateOf(1) }
    var loading by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshIndex by remember { mutableStateOf(videos.size) }
    var lastAutoLoadIndex by remember { mutableStateOf(-1) }
    var selectedVideo by remember { mutableStateOf<HomeVideo?>(null) }
    var searchPageVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<HomeVideo>>(emptyList()) }
    var searchLoading by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val gridState = rememberLazyGridState()
    var pullDistance by remember { mutableStateOf(0f) }
    var refreshTriggered by remember { mutableStateOf(false) }
    var searchBarVisible by remember { mutableStateOf(true) }
    val searchBarContentHeight by animateDpAsState(
        targetValue = if (searchBarVisible && selectedVideo == null) 64.dp else 8.dp,
        label = "home-search-bar-space",
    )

    suspend fun loadFeed(index: Int) {
        if (loading) return
        loading = true
        if (index == 0) refreshing = true
        errorMessage = null
        try {
            when (selectedFeed) {
                "推荐" -> {
                    BilibiliHomeRepository.loadRecommendations(index)
                    videos = BilibiliHomeRepository.cachedRecommendations()
                    refreshIndex = videos.size
                }
                "热门" -> {
                    val page = if (index == 0) 1 else hotPage + 1
                    BilibiliHomeRepository.loadHot(page)
                    videos = BilibiliHomeRepository.cachedHot()
                    hotPage = page
                    refreshIndex = videos.size
                }
                else -> {
                    videos = emptyList()
                    errorMessage = "$selectedFeed 分类正在迁移中"
                }
            }
            if (index == 0) lastAutoLoadIndex = -1
        } catch (error: Exception) {
            errorMessage = error.message ?: "网络请求失败，请稍后重试"
        } finally {
            loading = false
            refreshing = false
            pullDistance = 0f
            refreshTriggered = false
        }
    }
    val searchBarConnection = remember(gridState, searchBarVisible) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput && selectedVideo == null) {
                    val hasScrolled = gridState.firstVisibleItemIndex > 0 ||
                        gridState.firstVisibleItemScrollOffset > 0
                    if (hasScrolled) {
                        if (consumed.y < -3f) searchBarVisible = false
                        else if (consumed.y > 3f) searchBarVisible = true
                    } else if (consumed.y > 3f) {
                        searchBarVisible = true
                    }
                }
                return Offset.Zero
            }
        }
    }
    val pullRefreshConnection = remember(loading, videos.isEmpty()) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && gridState.firstVisibleItemIndex == 0 && gridState.firstVisibleItemScrollOffset == 0 && !loading) {
                    if (available.y > 0f) {
                        pullDistance += available.y
                        // Only arm the refresh while dragging. The request starts after release.
                        if (pullDistance > 96f) {
                            refreshTriggered = true
                        }
                    } else if (available.y < 0f) {
                        pullDistance = 0f
                        refreshTriggered = false
                    }
                }
                return Offset.Zero
            }
            override suspend fun onPostFling(consumed: androidx.compose.ui.unit.Velocity, available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                if (pullDistance > 96f && refreshTriggered && !loading) {
                    refreshTriggered = false
                    scope.launch { loadFeed(0) }
                } else {
                    pullDistance = 0f
                    refreshTriggered = false
                }
                return androidx.compose.ui.unit.Velocity.Zero
            }
        }
    }

    BackHandler(enabled = searchPageVisible) { searchPageVisible = false }

    LaunchedEffect(selectedVideo != null) {
        onPlayerVisibilityChanged(selectedVideo != null)
    }

    LaunchedEffect(Unit) {
        if (videos.isEmpty()) loadFeed(0)
    }

    LaunchedEffect(gridState, loading, refreshIndex, videos.size, selectedVideo) {
        if (selectedVideo != null || loading || videos.isEmpty()) return@LaunchedEffect
        snapshotFlow {
            val layout = gridState.layoutInfo
            val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible to layout.totalItemsCount
        }.collect { (lastVisible, totalItems) ->
            if (totalItems > 0 && lastVisible >= totalItems - 5 &&
                refreshIndex > 0 && lastAutoLoadIndex != refreshIndex && !loading
            ) {
                lastAutoLoadIndex = refreshIndex
                scope.launch { loadFeed(refreshIndex) }
            }
        }
    }

    if (selectedVideo != null) {
        VideoPlayerScreen(
            video = selectedVideo!!,
            onBack = { selectedVideo = null },
            modifier = modifier,
        )
    } else {
    Box(modifier = modifier.fillMaxSize()) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .nestedScroll(pullRefreshConnection)
            .nestedScroll(searchBarConnection),
        contentPadding = PaddingValues(
            start = PiliPlusUiTokens.PageHorizontalPadding,
            top = searchBarContentHeight,
            end = PiliPlusUiTokens.PageHorizontalPadding,
            bottom = 112.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            HomeFeedTabs(
                selected = selectedFeed,
                onSelect = { tab ->
                    if (selectedFeed != tab) {
                        selectedFeed = tab
                        videos = if (tab == "推荐") BilibiliHomeRepository.cachedRecommendations()
                            else if (tab == "热门") BilibiliHomeRepository.cachedHot() else emptyList()
                        hotPage = 1
                        refreshIndex = videos.size
                        lastAutoLoadIndex = -1
                        scope.launch { loadFeed(0) }
                    }
                },
            )
        }
        if (errorMessage != null && videos.isEmpty()) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                FeedMessage(
                    title = if (selectedFeed == "推荐") "首页推荐暂时不可用" else "$selectedFeed 暂时不可用",
                    message = errorMessage ?: "请检查网络连接后重试",
                    action = "重新加载",
                    onAction = { scope.launch { loadFeed(0) } },
                )
            }
        } else if (videos.isEmpty() && loading) {
            items(6) {
                VideoSkeleton()
            }
        } else {
            items(videos, key = { it.aid }) { video ->
                HomeVideoCard(video, onClick = { selectedVideo = video })
            }
            if (errorMessage != null) {
                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "加载更多失败：$errorMessage",
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                FeedFooter(
                    loading = loading,
                    onLoadMore = { scope.launch { loadFeed(refreshIndex) } },
                )
            }
        }
    }
    if (pullDistance > 0f || refreshing) {
        Box(
            modifier = Modifier.align(Alignment.TopCenter).padding(top = searchBarContentHeight + with(androidx.compose.ui.platform.LocalDensity.current) { pullDistance.toDp() })
                .size(40.dp).background(MiuixTheme.colorScheme.surfaceContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (refreshing) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp,
                    color = MiuixTheme.colorScheme.primary,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "下拉刷新",
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp).graphicsLayer {
                        rotationZ = (pullDistance / 96f * 360f).coerceIn(0f, 360f)
                    },
                )
            }
        }
    }
    AnimatedVisibility(
        visible = searchBarVisible && selectedVideo == null,
        modifier = Modifier.align(Alignment.TopCenter),
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
    ) {
        HomeHeader(onOpenMine = onOpenMine, onOpenSearch = { searchPageVisible = true })
    }
    if (searchPageVisible) {
        SearchPage(
            modifier = Modifier.fillMaxSize(),
            query = searchQuery,
            onQueryChange = { searchQuery = it },
            results = searchResults,
            loading = searchLoading,
            error = searchError,
            onBack = { searchPageVisible = false },
            onSearch = {
                val query = searchQuery.trim()
                if (query.isNotEmpty()) scope.launch {
                    searchLoading = true
                    searchError = null
                    searchResults = emptyList()
                    try {
                        searchResults = BilibiliHomeRepository.searchVideos(query, BilibiliMineRepository.storedCookie(context))
                        if (searchResults.isEmpty()) searchError = "没有找到相关视频"
                    } catch (failure: Exception) {
                        searchError = failure.message ?: "搜索失败，请稍后重试"
                    } finally {
                        searchLoading = false
                    }
                }
            },
            onSelectVideo = { selectedVideo = it; searchPageVisible = false },
        )
    }}
    }
}

@Composable
private fun SearchPage(
    modifier: Modifier,
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<HomeVideo>,
    loading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onSelectVideo: (HomeVideo) -> Unit,
) {
    Column(
        modifier = modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(Icons.Rounded.ArrowBack, contentDescription = "返回", modifier = Modifier.clickable(onClick = onBack).padding(8.dp), tint = MiuixTheme.colorScheme.onSurface)
            Text("搜索", fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = MiuixTheme.colorScheme.onSurface)
        }
        Row(
            modifier = Modifier.fillMaxWidth().background(MiuixTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = TextStyle(color = MiuixTheme.colorScheme.onSurface, fontSize = 15.sp),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(MiuixTheme.colorScheme.primary),
                modifier = Modifier.weight(1f).padding(vertical = 6.dp),
                decorationBox = { inner ->
                    Box {
                        if (query.isBlank()) Text("输入视频关键词", color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        inner()
                    }
                },
            )
            TextButton(enabled = !loading && query.isNotBlank(), onClick = onSearch) { Text("搜索") }
        }
        if (loading) androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        error?.let { Text(it, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, fontSize = 12.sp) }
        if (results.isEmpty() && !loading && error == null) Text("搜索视频内容", color = MiuixTheme.colorScheme.onSurfaceVariantSummary, fontSize = 13.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(results, key = { it.aid }) { result ->
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onSelectVideo(result) }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AsyncImage(
                        model = result.cover,
                        contentDescription = null,
                        modifier = Modifier.size(width = 120.dp, height = 76.dp).clip(RoundedCornerShape(9.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(result.title, fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurface, maxLines = 2)
                        Text(result.author, fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeHeader(onOpenMine: () -> Unit, onOpenSearch: () -> Unit) {
    val context = LocalContext.current
    var loggedUser by remember { mutableStateOf<BiliUser?>(null) }
    LaunchedEffect(Unit) { loggedUser = BilibiliLoginRepository.currentUser(context) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).height(52.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PiliPlusCard(
            modifier = Modifier.weight(1f).height(48.dp).clickable(onClick = onOpenSearch),
            contentPadding = 12.dp,
            colors = CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                contentColor = MiuixTheme.colorScheme.onSurface,
            ),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Text("搜索视频、番剧和 UP 主", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, maxLines = 1)
            }
        }
        Box(
            modifier = Modifier.size(48.dp).clip(CircleShape)
                .background(MiuixTheme.colorScheme.surfaceContainerHigh)
                .clickable(onClick = onOpenMine),
            contentAlignment = Alignment.Center,
        ) {
            if (!loggedUser?.face.isNullOrBlank()) {
                AsyncImage(
                    model = loggedUser?.face,
                    contentDescription = "我的账号",
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(Icons.Rounded.Person, contentDescription = "我的", tint = MiuixTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun HomeFeedTabs(selected: String, onSelect: (String) -> Unit) {
    val tabs = listOf("直播", "推荐", "热门", "分区", "番剧", "影视")
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        tabs.forEach { tab ->
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelect(tab) }
                    .padding(horizontal = 7.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = tab,
                    color = if (selected == tab) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = if (selected == tab) FontWeight.SemiBold else FontWeight.Normal,
                )
                Box(
                    modifier = Modifier
                        .width(24.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                        .background(if (selected == tab) MiuixTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent),
                )
            }
        }
    }
}

@Composable
private fun HomeVideoCard(video: HomeVideo, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)) {
            AsyncImage(
                model = video.cover,
                contentDescription = video.title,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            if (video.durationSeconds > 0) {
                Text(
                    text = formatDuration(video.durationSeconds),
                    fontSize = 10.sp,
                    color = androidx.compose.ui.graphics.Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.68f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Column(
            modifier = Modifier.padding(horizontal = 9.dp).padding(bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = video.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = MiuixTheme.colorScheme.onSurface,
                maxLines = 2,
                minLines = 2,
            )
            Text(
                text = video.author.ifBlank { "哔哩哔哩用户" },
                fontSize = 11.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
            Text(
                text = listOfNotNull(
                    video.views.takeIf { it.isNotBlank() },
                    video.danmaku.takeIf { it.isNotBlank() }?.let { "$it 弹幕" },
                ).joinToString(" · "),
                fontSize = 10.sp,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun FeedMessage(
    title: String,
    message: String,
    action: String,
    onAction: () -> Unit,
) {
    PiliPlusCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(message, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
            androidx.compose.material3.TextButton(onClick = onAction) {
                Text(action, color = MiuixTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun VideoSkeleton() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(15.dp))
                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
        )
        Box(
            modifier = Modifier.fillMaxWidth(0.9f).height(13.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
        )
        Box(
            modifier = Modifier.fillMaxWidth(0.55f).height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(MiuixTheme.colorScheme.surfaceContainerHigh),
        )
    }
}

@Composable
private fun FeedFooter(
    loading: Boolean,
    onLoadMore: () -> Unit,
) {
    androidx.compose.material3.TextButton(
        onClick = onLoadMore,
        enabled = !loading,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
    ) {
        Text(if (loading) "正在加载…" else "加载更多", color = MiuixTheme.colorScheme.primary)
    }
}

private fun formatDuration(seconds: Int): String {
    val minutes = seconds / 60
    val remainder = seconds % 60
    return "%d:%02d".format(minutes, remainder)
}
