package dev.sukihoshino.piliplus.miuix.ui.screen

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.sukihoshino.piliplus.miuix.data.BilibiliHomeRepository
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
) {
    var videos by remember { mutableStateOf<List<HomeVideo>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var refreshIndex by remember { mutableStateOf(0) }
    val scope = rememberCoroutineScope()

    suspend fun loadFeed(index: Int) {
        loading = true
        errorMessage = null
        try {
            val result = BilibiliHomeRepository.loadRecommendations(index)
            videos = if (index == 0) result else videos + result
            refreshIndex = if (index == 0) result.size else refreshIndex + result.size
        } catch (error: Exception) {
            errorMessage = error.message ?: "网络请求失败，请稍后重试"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        loadFeed(0)
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = PiliPlusUiTokens.PageHorizontalPadding,
            top = PiliPlusUiTokens.PageVerticalPadding,
            end = PiliPlusUiTokens.PageHorizontalPadding,
            bottom = 112.dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
            HomeHeader(
                loading = loading,
                onRefresh = { scope.launch { loadFeed(0) } },
            )
        }
        if (errorMessage != null && videos.isEmpty()) {
            item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(maxLineSpan) }) {
                FeedMessage(
                    title = "首页推荐暂时不可用",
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
                HomeVideoCard(video)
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
}

@Composable
private fun HomeHeader(
    loading: Boolean,
    onRefresh: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PiliPlusCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PiliPlusUiTokens.HeroContentPadding,
            cornerRadius = 28.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "PILIPLUS · MIUIX",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MiuixTheme.colorScheme.primary,
                    )
                    Text(
                        text = "为你推荐",
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onSecondaryContainer,
                    )
                    Text(
                        text = "来自哔哩哔哩的个性化视频流",
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                }
                androidx.compose.material3.IconButton(
                    onClick = onRefresh,
                    enabled = !loading,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "刷新推荐",
                        tint = MiuixTheme.colorScheme.primary,
                    )
                }
            }
        }
        PiliPlusCard(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = 14.dp,
            colors = CardDefaults.defaultColors(
                color = MiuixTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.84f),
                contentColor = MiuixTheme.colorScheme.onSurface,
            ),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                )
                Text(
                    text = "搜索视频、番剧和 UP 主",
                    fontSize = 14.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
        Text(
            text = if (loading) "正在获取推荐内容…" else "推荐视频",
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
private fun HomeVideoCard(video: HomeVideo) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(17.dp))
            .background(MiuixTheme.colorScheme.surfaceContainer)
            .clickable { /* Video detail route will be migrated next. */ },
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
