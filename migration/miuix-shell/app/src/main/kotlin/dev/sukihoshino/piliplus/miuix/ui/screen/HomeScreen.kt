package dev.sukihoshino.piliplus.miuix.ui.screen

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.input.nestedscroll.nestedScroll
import dev.sukihoshino.piliplus.miuix.ui.components.PiliPlusCard
import dev.sukihoshino.piliplus.miuix.ui.components.PiliPlusInfoRow
import dev.sukihoshino.piliplus.miuix.ui.components.PiliPlusSectionTitle
import dev.sukihoshino.piliplus.miuix.ui.theme.PiliPlusUiTokens

@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    scrollBehavior: ScrollBehavior,
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        contentPadding = PaddingValues(
            horizontal = PiliPlusUiTokens.PageHorizontalPadding,
            vertical = PiliPlusUiTokens.PageVerticalPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(PiliPlusUiTokens.SectionSpacing),
    ) {
        item {
            WelcomeCard()
        }

        item {
            SearchEntryCard()
        }

        item {
            PiliPlusSectionTitle(
                title = "内容入口",
                subtitle = "常用内容分类，后续会接入真实列表。",
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(PiliPlusUiTokens.CardSpacing)) {
                QuickEntryCard(
                    title = "视频",
                    description = "推荐与分区",
                    icon = Icons.Rounded.PlayArrow,
                    modifier = Modifier.weight(1f),
                )
                QuickEntryCard(
                    title = "番剧",
                    description = "追番与时间表",
                    icon = Icons.Rounded.FavoriteBorder,
                    modifier = Modifier.weight(1f),
                )
                QuickEntryCard(
                    title = "我的",
                    description = "账户与收藏",
                    icon = Icons.Rounded.Person,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            PiliPlusSectionTitle(
                title = "继续观看",
                subtitle = "播放器和播放记录接入后，会在这里恢复进度。",
            )
        }

        item {
            ContinueWatchingCard()
        }

        item {
            PiliPlusSectionTitle(
                title = "迁移模块",
                subtitle = "先搭好页面骨架，再按功能逐项迁移。",
            )
        }

        item {
            MigrationModulesCard()
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun WelcomeCard() {
    PiliPlusCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PiliPlusUiTokens.HeroContentPadding,
        cornerRadius = PiliPlusUiTokens.HeroCornerRadius,
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.secondaryContainerVariant,
            contentColor = MiuixTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Text(
                    text = "PILIPLUS · MIUIX",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.primary,
                )
                Text(
                    text = "PiliPlus",
                    fontSize = 29.sp,
                    fontWeight = FontWeight.Bold,
                    color = MiuixTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = "原生体验，从这里开始。",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = "Flutter 版本继续保留，原生界面会在独立模块中逐步重建。",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f),
                )
            }

            Box(
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
    }
}

@Composable
private fun SearchEntryCard() {
    PiliPlusCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surfaceContainerHigh,
            contentColor = MiuixTheme.colorScheme.onSurface,
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "搜索视频、番剧和 UP 主",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "搜索交互将在后续迁移阶段接入",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun QuickEntryCard(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
) {
    PiliPlusCard(
        modifier = modifier,
        contentPadding = 12.dp,
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surfaceContainer,
            contentColor = MiuixTheme.colorScheme.onSurface,
        ),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MiuixTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = title,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = description,
            fontSize = 11.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

@Composable
private fun ContinueWatchingCard() {
    PiliPlusCard(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surfaceContainer,
            contentColor = MiuixTheme.colorScheme.onSurface,
        ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(width = 76.dp, height = 66.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MiuixTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "播放器模块待迁移",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "接入后将显示最近播放、播放进度和离线缓存。",
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
        }
    }
}

@Composable
private fun MigrationModulesCard() {
    PiliPlusCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = 12.dp,
    ) {
        val rows = listOf(
            Triple(Icons.Rounded.PlayArrow, "视频与播放器", "播放、解码、弹幕和字幕"),
            Triple(Icons.Rounded.Search, "搜索与发现", "综合搜索、分区和筛选"),
            Triple(Icons.Rounded.FavoriteBorder, "动态与关注", "动态、关注列表和互动"),
            Triple(Icons.Rounded.Person, "账户与个人中心", "登录态、消息、收藏和历史"),
        )

        rows.forEachIndexed { index, row ->
            if (index > 0) {
                HorizontalDivider()
            }
            PiliPlusInfoRow(
                icon = row.first,
                title = row.second,
                summary = row.third,
            )
        }
    }
}
